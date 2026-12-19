"""Enrich Bulgarian vocabulary, lemmas, POS, and full-sentence parses via bg-nlp-app.

Queries the local Bulgarian NLP web service (CLASSLA-Stanza + BulTreeBank,
from the sibling project "Bulgarian word analysis and full-sentence parsing",
default http://127.0.0.1:5000) to produce:

  1. Exact BulTreeBank lemmas, UPOS tags, Bulgarian POS labels, and
     morphological notes for every vocabulary word (filling all 4,500+
     missing POS tags and cleaning capitalization / inflected single-word
     machine glosses while leaving every human gloss untouched).
  2. Full BulTreeBank dependency parses (form, lemma, UPOS, head, deprel,
     compact morphological features) and grammatical quality scores for
     every unique Bulgarian sentence across sentences.json and grammar.json.
  3. A verified Bulgarian inflected-form -> lemma lookup map mined from
     every parsed sentence and gloss plus BulTreeBank-verified noun,
     adjective, and verb inflections for HSK 1-4 lemmas, powering offline
     lemmatized dictionary search on Android.

Output:
    data/bg_nlp_enrichment.json   (cached artifact consumed by 08_build_content_db.py)

Usage:
    python pipeline/14_enrich_bulgarian_nlp.py
    python pipeline/14_enrich_bulgarian_nlp.py --url http://127.0.0.1:5000
    python pipeline/14_enrich_bulgarian_nlp.py --resume
"""

from __future__ import annotations

import argparse
import json
import os
import re
import sqlite3
import sys
import time
import urllib.error
import urllib.request
from typing import Any

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pinyin_utils import DATA, RAW, ROOT  # noqa: E402

DEFAULT_URL = os.environ.get("BG_NLP_URL", "http://127.0.0.1:5000")

VOCAB_JSON = os.path.join(DATA, "vocab_hsk.json")
GRAMMAR_JSON = os.path.join(DATA, "grammar.json")
SENTENCES_JSON = os.path.join(DATA, "sentences.json")
BG_GLOSS = os.path.join(RAW, "bg_zh_wiktionary.json")
BG_TRANSLATIONS = os.path.join(DATA, "bg_translations.json")
HANZI_DB = os.path.join(DATA, "hanzi.db")
CURRICULUM_DIR = os.path.join(ROOT, "curriculum")
MISSING_GLOSSES_REF = os.path.join(
    os.path.dirname(os.path.abspath(__file__)), "reference", "bg_missing_glosses.json"
)
MISSING_GRAMMAR_EX_REF = os.path.join(
    os.path.dirname(os.path.abspath(__file__)), "reference", "bg_missing_grammar_examples.json"
)
OUT_JSON = os.path.join(DATA, "bg_nlp_enrichment.json")

# Bulgarian readable POS labels matching bg-nlp-app (CLASSLA + BulTreeBank).
UPOS_BG: dict[str, str] = {
    "ADJ": "прилагателно име",
    "ADP": "предлог",
    "ADV": "наречие",
    "AUX": "спомагателен глагол",
    "CCONJ": "съюз",
    "DET": "определител",
    "INTJ": "междуметие",
    "NOUN": "съществително име",
    "NUM": "числително име",
    "PART": "частица",
    "PRON": "местоимение",
    "PROPN": "собствено име",
    "PUNCT": "препинателен знак",
    "SCONJ": "съюз",
    "SYM": "символ",
    "VERB": "глагол",
    "X": "друго",
}

# Short legacy POS codes used in words.pos when the original CC-CEDICT/HSK
# entry left pos empty.
UPOS_TO_SHORT_POS: dict[str, str] = {
    "NOUN": "n.",
    "PROPN": "n.",
    "VERB": "v.",
    "AUX": "v.",
    "ADJ": "adj.",
    "ADV": "adv.",
    "NUM": "num.",
    "PRON": "pron.",
    "DET": "pron.",
    "ADP": "prep.",
    "PART": "part.",
    "CCONJ": "conj.",
    "SCONJ": "conj.",
    "INTJ": "int.",
}

# Compact feature encoding keys we retain for Android morphological hints &
# Bulgarian -> Chinese grammar tips.
KEEP_FEATS: list[tuple[str, str]] = [
    ("Tense", "T"),
    ("Person", "P"),
    ("Number", "N"),
    ("Gender", "G"),
    ("Definite", "D"),
    ("Aspect", "A"),
    ("Mood", "M"),
    ("Degree", "Deg"),
    ("Voice", "V"),
    ("VerbForm", "VF"),
    ("Polarity", "Pol"),
    ("Case", "C"),
    ("PronType", "PT"),
]

# Bulgarian stop lemmas excluded from secondary lemma indexing (unless the
# gloss itself consists only of that word, e.g. 和 -> "и", 在 -> "в").
BG_STOP_LEMMAS = {
    "да", "се", "си", "за", "на", "в", "във", "от", "с", "със", "по", "при",
    "до", "под", "над", "пред", "зад", "между", "без", "през", "към", "или",
    "и", "а", "но", "че", "което", "който", "която", "които", "т", "н",
    "нещо", "някой", "някакъв", "един", "една", "едно", "едни",
}

CYRILLIC_WORD_RE = re.compile(r"^[а-яА-ЯёЁъЪьЬ\-]+$")
LATIN_TOKEN_RE = re.compile(r"^[A-Za-z]{3,}$")
ALLOWED_LATIN_TOKENS = {
    "iPhone", "Apple", "Google", "WiFi", "DVD", "CD", "TV", "VIP", "GPS",
    "USB", "PDF", "LED", "CPU", "DNA", "RNA", "NBA", "BBC", "CNN", "UN",
    "EU", "USA", "UK", "HSK", "RMB", "CNY", "USD", "EUR", "ATM", "SIM",
    "App", "Email", "Internet", "OK", "Mary", "Tom", "John", "Jack", "Nancy",
    "Mike", "Lisa", "Anna", "Peter", "Paul", "David", "Mark", "Kate", "Jane",
    "Bill", "Bob", "Sam", "Ben", "Dan", "Jim", "Joe", "Ken", "Max", "Tim",
}

# Pre-compiled whitespace/punctuation cleanup regexes.
SPACE_BEFORE_PUNCT_RE = re.compile(r"\s+([.,!?;:])")
MULTI_SPACE_RE = re.compile(r"\s{2,}")
SENTENCE_SPLIT_RISK_RE = re.compile(r"[.!?…]\s+\S")
PAREN_RE = re.compile(r"\([^)]*\)")
STRESS_MARK_RE = re.compile(r"[\u0300\u0301]")
BULTREEBANK_REFL_RE = re.compile(r"-\((?:се|си)\)$", re.IGNORECASE)


# ------------------------------------------------------------------ text utils


def clean_bg_text(text: str) -> str:
    """Normalize Bulgarian spacing and stray spaces before punctuation."""
    s = (text or "").strip()
    if not s:
        return ""
    s = SPACE_BEFORE_PUNCT_RE.sub(r"\1", s)
    s = MULTI_SPACE_RE.sub(" ", s)
    return s.strip()


def strip_stress(text: str) -> str:
    return STRESS_MARK_RE.sub("", text or "")


def clean_bg_lemma(lemma: str) -> str:
    """Normalize a BulTreeBank lemma for dictionary & search use.

    BulTreeBank annotates transitive/reflexive verbs with trailing `-(се)` or
    `-(си)` (e.g. `ям-(се)`, `отивам-(си)`, `запазвам-(се)`). Stripping that
    marker yields the standard Bulgarian dictionary citation form.
    """
    s = strip_stress((lemma or "").strip())
    s = BULTREEBANK_REFL_RE.sub("", s)
    return s.strip()


def strip_leaked_english_zh(zh: str) -> str:
    """Strip leaked English explanations from Chinese grammar examples."""
    s = (zh or "").strip()
    if not s:
        return ""
    # Some AllSet wiki exports appended English notes right after Chinese punctuation.
    m = re.search(r"([。？！!])\s*(?:\"[A-Za-z]|[A-Za-z]{2,})", s)
    if m:
        return s[: m.start() + 1].strip()
    return s


def strip_leaked_english_pinyin(pinyin: str) -> str:
    s = (pinyin or "").strip()
    if not s:
        return ""
    m = re.search(r"([.?!])([A-Z][a-z']+\s+[a-z])", s)
    if m:
        return s[: m.start() + 1].strip()
    return s


def encode_feats(feats: dict[str, str] | None) -> str:
    if not feats:
        return ""
    parts: list[str] = []
    for full_key, short_key in KEEP_FEATS:
        val = feats.get(full_key)
        if val:
            parts.append(f"{short_key}={val}")
    return "|".join(parts)


def compact_tokens(tokens: list[dict[str, Any]]) -> list[list[Any]]:
    """Serialize bg-nlp-app tokens into compact [form, lemma, upos, head, deprel, feats]."""
    out: list[list[Any]] = []
    for t in tokens:
        out.append([
            t.get("text") or "",
            clean_bg_lemma(t.get("lemma") or ""),
            t.get("upos") or "",
            int(t.get("head") or 0),
            t.get("deprel") or "",
            encode_feats(t.get("feats")),
        ])
    return out


def format_word_morph(upos: str, feats: dict[str, str]) -> str:
    """Return a concise learner-friendly Bulgarian morphological label for a word."""
    parts: list[str] = []
    if upos == "NOUN":
        g = {"Masc": "мъжки род", "Fem": "женски род", "Neut": "среден род"}.get(
            feats.get("Gender", "")
        )
        if g:
            parts.append(g)
    elif upos == "VERB":
        a = {"Imp": "несвършен вид", "Perf": "свършен вид"}.get(
            feats.get("Aspect", "")
        )
        if a:
            parts.append(a)
    return ", ".join(parts)


def score_sentence_quality(text: str, tokens: list[dict[str, Any]]) -> int:
    """Score Bulgarian sentence grammaticality/cleanliness from 0..100."""
    s = clean_bg_text(text)
    if not s or not tokens:
        return 0
    score = 100

    # All-caps gibberish like "ДИБС"
    letters = [c for c in s if c.isalpha()]
    if len(letters) >= 3 and all(c.isupper() for c in letters):
        score -= 45

    content = [t for t in tokens if (t.get("upos") or "") not in ("PUNCT", "SYM")]
    if not content:
        return 10

    # Penalize unknown/garbled tokens and stray English words.
    x_count = sum(1 for t in content if t.get("upos") == "X")
    score -= min(40, x_count * 20)

    bad_latin = 0
    for t in content:
        txt = t.get("text") or ""
        if LATIN_TOKEN_RE.match(txt) and txt not in ALLOWED_LATIN_TOKENS:
            bad_latin += 1
    score -= min(40, bad_latin * 20)

    # Check whether sentence has a predicate / root verb or copula when >= 4 tokens.
    has_pred = any(t.get("upos") in ("VERB", "AUX") for t in content)
    has_root = any(t.get("deprel") == "root" for t in content)
    if not has_root:
        score -= 20
    if len(content) >= 4 and not has_pred:
        score -= 20

    # Penalize unbalanced quotes or brackets.
    if s.count("(") != s.count(")") or s.count("[") != s.count("]"):
        score -= 15

    # Penalize machine-translation artifacts (repeated identical content words in a row).
    for i in range(1, len(content)):
        a = (content[i - 1].get("text") or "").lower()
        b = (content[i].get("text") or "").lower()
        if a and a == b and len(a) >= 3:
            score -= 15
            break

    return max(0, min(100, score))


# --------------------------------------------------------------- HTTP client


class BgNlpClient:
    """Thin stdlib HTTP client for bg-nlp-app (http://127.0.0.1:5000)."""

    def __init__(self, base_url: str = DEFAULT_URL, timeout: float = 120.0):
        self.base_url = base_url.rstrip("/")
        self.timeout = timeout
        self.requests_made = 0

    def _get(self, path: str) -> dict[str, Any]:
        req = urllib.request.Request(f"{self.base_url}{path}", method="GET")
        with urllib.request.urlopen(req, timeout=self.timeout) as resp:
            self.requests_made += 1
            return json.loads(resp.read().decode("utf-8"))

    def _post(self, path: str, payload: dict[str, Any]) -> dict[str, Any]:
        data = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        req = urllib.request.Request(
            f"{self.base_url}{path}",
            data=data,
            headers={"Content-Type": "application/json; charset=utf-8"},
            method="POST",
        )
        with urllib.request.urlopen(req, timeout=self.timeout) as resp:
            self.requests_made += 1
            return json.loads(resp.read().decode("utf-8"))

    def health(self) -> dict[str, Any]:
        return self._get("/api/health")

    def parse(self, text: str) -> list[list[dict[str, Any]]]:
        res = self._post("/api/parse", {"text": text})
        return [s.get("tokens") or [] for s in (res.get("sentences") or [])]

    def analyze(self, word: str) -> list[dict[str, Any]]:
        res = self._post("/api/analyze", {"word": word})
        return res.get("tokens") or []

    def conjugate(self, lemma: str) -> dict[str, Any]:
        return self._post("/api/conjugate", {"lemma": lemma})


def _merge_multi_sentences(sents: list[list[dict[str, Any]]]) -> list[dict[str, Any]]:
    """Merge multi-sentence parse output into a single offset-adjusted token list."""
    if not sents:
        return []
    if len(sents) == 1:
        return sents[0]
    merged: list[dict[str, Any]] = []
    offset = 0
    for sent in sents:
        for tok in sent:
            t = dict(tok)
            t["id"] = int(t.get("id") or 0) + offset
            head = int(t.get("head") or 0)
            t["head"] = (head + offset) if head > 0 else 0
            merged.append(t)
        offset += len(sent)
    return merged


def _strip_synthetic_period(
    tokens: list[dict[str, Any]], added_period: bool
) -> list[dict[str, Any]]:
    if added_period and tokens and tokens[-1].get("text") == ".":
        return tokens[:-1]
    return tokens


def _parse_batch_exact(
    client: BgNlpClient,
    items: list[tuple[str, bool]],
) -> list[list[dict[str, Any]]]:
    """Parse a batch of (prepared_text, added_period) with guaranteed 1-to-1 alignment."""
    if not items:
        return []
    if len(items) == 1:
        text, added = items[0]
        sents = client.parse(text)
        merged = _merge_multi_sentences(sents)
        return [_strip_synthetic_period(merged, added)]

    joined = "\n".join(text for text, _ in items)
    sents = client.parse(joined)
    if len(sents) == len(items):
        return [
            _strip_synthetic_period(sent, added)
            for sent, (_, added) in zip(sents, items)
        ]

    # Sentence splitter either split one item into 2+ sentences or merged two items.
    # Bisect recursively so only the offending item pays a single-item request.
    mid = len(items) // 2
    return _parse_batch_exact(client, items[:mid]) + _parse_batch_exact(
        client, items[mid:]
    )


def parse_texts_batched(
    client: BgNlpClient,
    texts: list[str],
    *,
    max_batch: int = 40,
    max_chars: int = 3400,
    progress_label: str = "",
) -> dict[str, list[dict[str, Any]]]:
    """Parse unique strings in batches while guaranteeing exact 1-to-1 alignment."""
    unique: list[str] = []
    seen: set[str] = set()
    for t in texts:
        c = clean_bg_text(t)
        if c and c not in seen:
            seen.add(c)
            unique.append(c)

    result: dict[str, list[dict[str, Any]]] = {}
    if not unique:
        return result

    t0 = time.perf_counter()
    batch_keys: list[str] = []
    batch_items: list[tuple[str, bool]] = []
    batch_chars = 0

    def flush() -> None:
        nonlocal batch_keys, batch_items, batch_chars
        if not batch_items:
            return
        parsed = _parse_batch_exact(client, batch_items)
        for k, toks in zip(batch_keys, parsed):
            result[k] = toks
        batch_keys = []
        batch_items = []
        batch_chars = 0

    for idx, text in enumerate(unique, 1):
        # Single-item path for multi-sentence strings so they don't break batch alignment.
        if SENTENCE_SPLIT_RISK_RE.search(text) or "\n" in text:
            flush()
            sents = client.parse(text[:4800])
            result[text] = _merge_multi_sentences(sents)
        else:
            needs_dot = text[-1] not in ".!?…"
            prepared = f"{text}." if needs_dot else text
            if (
                len(batch_items) >= max_batch
                or batch_chars + len(prepared) + 1 > max_chars
            ):
                flush()
            batch_keys.append(text)
            batch_items.append((prepared, needs_dot))
            batch_chars += len(prepared) + 1

        if progress_label and idx % 2000 == 0:
            elapsed = time.perf_counter() - t0
            rate = idx / max(elapsed, 0.01)
            print(
                f"  [{progress_label}] {idx:,}/{len(unique):,} "
                f"({rate:.1f}/s, {client.requests_made} HTTP calls)",
                flush=True,
            )

    flush()
    if progress_label:
        elapsed = time.perf_counter() - t0
        print(
            f"  [{progress_label}] done: {len(result):,} items in {elapsed:.1f}s "
            f"({client.requests_made} total HTTP calls)",
            flush=True,
        )
    return result


# --------------------------------------------------------- word NLP extraction


def split_bg_gloss_senses(gloss_bg: str, gloss_source: str) -> list[str]:
    """Split a Bulgarian gloss into ordered senses for analysis."""
    if not gloss_bg:
        return []
    # For human+machine, keep the human head first, then machine parts.
    raw_parts = re.split(r"\s*/\s*|\s*;\s*", gloss_bg)
    out: list[str] = []
    for p in raw_parts:
        c = clean_bg_text(strip_stress(p))
        if c:
            out.append(c)
    return out


def _english_is_plural_noun(gloss_en: str) -> bool:
    """Rough guard so plural English glosses ('parents', 'glasses') stay plural."""
    first = re.split(r"[/;]", gloss_en or "")[0].strip().lower()
    first = PAREN_RE.sub("", first).strip()
    words = first.split()
    if not words:
        return False
    w = words[-1]
    return w.endswith("s") and not w.endswith(("ss", "us", "is", "os"))


def _english_has_proper_noun(gloss_en: str) -> bool:
    """True if any English sense contains an uppercase proper-noun token."""
    cleaned = PAREN_RE.sub("", gloss_en or "")
    for token in re.findall(r"[A-Za-z]+", cleaned):
        if token[0].isupper() and token not in ("I", "CL"):
            return True
    return False


def normalize_machine_sense(
    sense: str,
    tokens: list[dict[str, Any]],
    gloss_en: str,
) -> str:
    """Clean a single machine-translated Bulgarian sense using BulTreeBank parse.

    Fixes two common machine-translation flaws without altering meaning:
      1. Bogus leading capitalization on non-proper-nouns ("Често" -> "често").
      2. Inflected single-word nouns/adjectives ("Нормата" -> "норма",
         "Стабилна" -> "стабилен") and bare "да <verb>" verb forms
         ("Да разгледаме" -> "разглеждам", "да се свържете" -> "свържа се").
    """
    s = clean_bg_text(sense)
    if not s or not tokens:
        return s

    non_punct = [t for t in tokens if (t.get("upos") or "") not in ("PUNCT", "SYM")]
    if not non_punct:
        return s

    # Case 1: single content word with no punctuation/parentheses around it.
    if len(tokens) == 1 and len(non_punct) == 1:
        tok = non_punct[0]
        upos = tok.get("upos") or ""
        lemma = clean_bg_lemma(tok.get("lemma") or "")
        feats = tok.get("feats") or {}
        if upos == "PROPN" and _english_has_proper_noun(gloss_en):
            return s  # Preserve real proper nouns (Пекин, Китай, Азия)
        if lemma and CYRILLIC_WORD_RE.match(lemma):
            # Definite noun or feminine/neuter/plural adjective -> dictionary lemma.
            if upos == "NOUN" and feats.get("Definite") == "Def":
                if feats.get("Number") == "Sing" or not _english_is_plural_noun(gloss_en):
                    return lemma.lower()
            if upos == "NOUN" and feats.get("Number") == "Plur" and not _english_is_plural_noun(gloss_en):
                return lemma.lower()
            if upos == "ADJ" and (
                feats.get("Definite") == "Def"
                or feats.get("Gender") in ("Fem", "Neut")
                or feats.get("Number") == "Plur"
            ):
                return lemma.lower()
            if upos == "VERB":
                return lemma.lower()
        # Otherwise just fix bogus sentence-initial uppercase on non-PROPN.
        if s[0].isupper() and (len(s) == 1 or s[1:].islower()):
            return s[0].lower() + s[1:]
        return s

    # Case 2: bare "да <VERB>" or "да се/си <VERB>" (common M2M100/NLLB translation of "to <verb>").
    if "(" not in s and ")" not in s:
        if (
            len(non_punct) == 2
            and (non_punct[0].get("text") or "").lower() == "да"
            and non_punct[1].get("upos") == "VERB"
        ):
            lemma = clean_bg_lemma(non_punct[1].get("lemma") or "").lower()
            if lemma and CYRILLIC_WORD_RE.match(lemma):
                return lemma
        if (
            len(non_punct) == 3
            and (non_punct[0].get("text") or "").lower() == "да"
            and (non_punct[1].get("text") or "").lower() in ("се", "си")
            and non_punct[2].get("upos") == "VERB"
        ):
            refl = (non_punct[1].get("text") or "").lower()
            lemma = clean_bg_lemma(non_punct[2].get("lemma") or "").lower()
            if lemma and CYRILLIC_WORD_RE.match(lemma):
                return f"{lemma} {refl}"

    # General case: fix bogus leading capitalization unless the first word is a real PROPN.
    first_tok = tokens[0]
    if (
        not (first_tok.get("upos") == "PROPN" and _english_has_proper_noun(gloss_en))
        and s[0].isupper()
        and (len(s) == 1 or not s[:2].isupper())
    ):
        s = s[0].lower() + s[1:]

    return s


def pick_head_token(tokens: list[dict[str, Any]]) -> dict[str, Any] | None:
    """Pick the grammatical head content token of a parsed Bulgarian gloss."""
    content = [t for t in tokens if (t.get("upos") or "") not in ("PUNCT", "SYM", "X")]
    if not content:
        return None
    # Prefer the dependency root if it's a real content word (not auxiliary particle "да").
    for t in content:
        if t.get("deprel") == "root" and (t.get("text") or "").lower() not in ("да", "за"):
            return t
    # Otherwise prefer first VERB/NOUN/ADJ/ADV/NUM/PRON/PROPN.
    priority = ("VERB", "NOUN", "PROPN", "ADJ", "ADV", "NUM", "PRON", "INTJ", "ADP", "CCONJ", "SCONJ", "PART")
    for want in priority:
        for t in content:
            if t.get("upos") == want:
                return t
    return content[0]


def extract_word_enrichment(
    gloss_bg: str,
    gloss_en: str,
    gloss_source: str,
    existing_pos: str,
    parsed_map: dict[str, list[dict[str, Any]]],
) -> dict[str, Any]:
    """Derive Bulgarian lemma, UPOS, morph note, filled POS, and cleaned machine gloss."""
    senses = split_bg_gloss_senses(gloss_bg, gloss_source)
    if not senses:
        return {
            "bg_lemma": "",
            "bg_all_lemmas": [],
            "bg_upos": "",
            "bg_pos_bg": "",
            "bg_morph": "",
            "pos_filled": existing_pos or "",
            "gloss_bg_clean": None,
        }

    # Primary sense governs the word's primary lemma, UPOS, and morphology.
    primary_text = clean_bg_text(PAREN_RE.sub("", senses[0])) or senses[0]
    primary_tokens = parsed_map.get(primary_text) or parsed_map.get(senses[0]) or []
    head = pick_head_token(primary_tokens)

    bg_upos = (head.get("upos") or "") if head else ""
    bg_lemma = clean_bg_lemma(head.get("lemma") or "").lower() if head else ""
    bg_pos_bg = UPOS_BG.get(bg_upos, "")
    bg_morph = format_word_morph(bg_upos, (head.get("feats") or {}) if head else {})

    # Collect all searchable Bulgarian lemmas across all senses of the word.
    all_lemmas: list[str] = []
    seen_lemmas: set[str] = set()

    def add_lemma(lem: str) -> None:
        clean_l = clean_bg_lemma(lem).lower()
        if not clean_l or len(clean_l) < 1:
            return
        if not CYRILLIC_WORD_RE.match(clean_l):
            return
        if clean_l not in seen_lemmas:
            seen_lemmas.add(clean_l)
            all_lemmas.append(clean_l)

    if bg_lemma:
        add_lemma(bg_lemma)

    for sense in senses:
        cleaned_s = clean_bg_text(PAREN_RE.sub("", sense)) or sense
        toks = parsed_map.get(cleaned_s) or parsed_map.get(sense) or []
        content_toks = [
            t for t in toks if (t.get("upos") or "") not in ("PUNCT", "SYM", "X")
        ]
        single_token_sense = len(content_toks) == 1
        for tok in content_toks:
            lem = clean_bg_lemma(tok.get("lemma") or "").lower()
            if not lem:
                continue
            if not single_token_sense and lem in BG_STOP_LEMMAS:
                continue
            add_lemma(lem)

    # Fill missing words.pos from BulTreeBank UPOS.
    pos_filled = (existing_pos or "").strip()
    if not pos_filled and bg_upos:
        pos_filled = UPOS_TO_SHORT_POS.get(bg_upos, "")

    # Normalize machine glosses ONLY (never touch human or human+machine head).
    gloss_bg_clean: str | None = None
    if gloss_source == "machine":
        sep = " / " if "/" in gloss_bg else "; "
        norm_senses: list[str] = []
        seen_norm: set[str] = set()
        for raw_sense in re.split(r"\s*/\s*" if "/" in gloss_bg else r"\s*;\s*", gloss_bg):
            clean_raw = clean_bg_text(strip_stress(raw_sense))
            if not clean_raw:
                continue
            toks = parsed_map.get(clean_raw) or []
            norm = normalize_machine_sense(clean_raw, toks, gloss_en)
            key = norm.lower()
            if norm and key not in seen_norm:
                seen_norm.add(key)
                norm_senses.append(norm)
        rebuilt = sep.join(norm_senses)
        if rebuilt and rebuilt != gloss_bg:
            gloss_bg_clean = rebuilt

    return {
        "bg_lemma": bg_lemma,
        "bg_all_lemmas": all_lemmas,
        "bg_upos": bg_upos,
        "bg_pos_bg": bg_pos_bg,
        "bg_morph": bg_morph,
        "pos_filled": pos_filled,
        "gloss_bg_clean": gloss_bg_clean,
    }


# -------------------------------------------- Bulgarian inflection generator


def generate_bg_inflection_candidates(lemma: str, upos: str) -> list[str]:
    """Generate candidate Bulgarian inflected forms to be verified by BulTreeBank.

    Every generated candidate is verified through bg-nlp-app's CLASSLA-Stanza
    analyzer and KEPT ONLY IF BulTreeBank lemmatizes it back to `lemma`.
    """
    lem = strip_stress((lemma or "").strip().lower())
    if not lem or len(lem) < 2 or not CYRILLIC_WORD_RE.match(lem) or "-" in lem:
        return []

    cands: list[str] = []
    if upos == "NOUN":
        if lem.endswith("а"):
            stem = lem[:-1]
            cands.extend([f"{lem}та", f"{stem}и", f"{stem}ите"])
        elif lem.endswith("я"):
            stem = lem[:-1]
            cands.extend([f"{lem}та", f"{stem}и", f"{stem}ите"])
        elif lem.endswith("о"):
            stem = lem[:-1]
            cands.extend([f"{lem}то", f"{stem}а", f"{stem}ата"])
        elif lem.endswith("е"):
            stem = lem[:-1]
            cands.extend([f"{lem}то", f"{stem}та", f"{stem}тата", f"{stem}я", f"{stem}ята"])
        elif lem.endswith("й"):
            stem = lem[:-1]
            cands.extend([f"{stem}ят", f"{stem}я", f"{stem}и", f"{stem}ите", f"{stem}еве", f"{stem}евете"])
        else:
            # Consonant-ending masculine or feminine noun.
            cands.extend([
                f"{lem}ът", f"{lem}а", f"{lem}ят", f"{lem}я", f"{lem}та",
                f"{lem}и", f"{lem}ите", f"{lem}ове", f"{lem}овете",
                f"{lem}еве", f"{lem}евете", f"{lem}а",
            ])
            # Fleeting vowel (-ър/-ъл/-ен/-ък -> -р/-л/-н/-к)
            if len(lem) >= 4 and lem[-2] in ("ъ", "е"):
                dropped = lem[:-2] + lem[-1]
                cands.extend([f"{dropped}ът", f"{dropped}а", f"{dropped}и", f"{dropped}ите"])
    elif upos == "ADJ":
        if lem.endswith("и"):
            stem = lem[:-1]
            cands.extend([f"{stem}ят", f"{stem}я", f"{stem}а", f"{stem}ата", f"{stem}о", f"{stem}ото", f"{lem}те"])
        else:
            stem = lem
            if len(lem) >= 4 and lem[-2] in ("ъ", "е"):
                stem_alt = lem[:-2] + lem[-1]
            else:
                stem_alt = ""
            for st in [stem] + ([stem_alt] if stem_alt else []):
                cands.extend([
                    f"{st}ият", f"{st}ия", f"{st}а", f"{st}ата",
                    f"{st}о", f"{st}ото", f"{st}и", f"{st}ите",
                ])
            cands.extend([f"по-{lem}", f"най-{lem}"])
    elif upos == "VERB":
        if lem.endswith("ам") or lem.endswith("ям"):
            stem = lem[:-1]  # e.g. гледам -> гледа
            cands.extend([
                f"{stem}ш", stem, f"{stem}ме", f"{stem}те", f"{stem}т",
                f"{stem}х", f"{stem}ше", f"{stem}хме", f"{stem}хте", f"{stem}ха",
                f"{stem}л", f"{stem}ла", f"{stem}ло", f"{stem}ли",
                f"{stem}й", f"{stem}йте",
            ])
        elif lem.endswith("я"):
            stem = lem[:-1]
            cands.extend([
                f"{stem}иш", f"{stem}и", f"{stem}им", f"{stem}ите", f"{lem}т",
                f"{stem}еш", f"{stem}е", f"{stem}ем", f"{stem}ете",
                f"{stem}их", f"{stem}ише", f"{stem}ех", f"{stem}еше", f"{stem}иха", f"{stem}еха",
                f"{stem}ил", f"{stem}ила", f"{stem}или", f"{stem}й", f"{stem}йте",
            ])
        elif lem.endswith("а"):
            stem = lem[:-1]
            cands.extend([
                f"{stem}еш", f"{stem}е", f"{stem}ем", f"{stem}ете", f"{lem}т",
                f"{stem}иш", f"{stem}и", f"{stem}им", f"{stem}ите",
                f"{stem}ох", f"{stem}ах", f"{stem}ех", f"{stem}еше", f"{stem}оха", f"{stem}аха",
                f"{stem}ал", f"{stem}ала", f"{stem}али", f"{stem}ел", f"{stem}ели",
                f"{stem}и", f"{stem}ете",
            ])

    # Deduplicate and drop the lemma itself.
    out: list[str] = []
    seen: set[str] = {lem}
    for c in cands:
        if c and c not in seen:
            seen.add(c)
            out.append(c)
    return out


# --------------------------------------------------------------- data loading


def load_json(path: str) -> Any:
    if not os.path.exists(path):
        return None
    with open(path, encoding="utf-8") as fh:
        return json.load(fh)


def load_hand_and_missing_glosses() -> tuple[dict[str, str], dict[str, str]]:
    """Load curriculum hand glosses + reference missing glosses."""
    hand: dict[str, str] = {}
    if os.path.isdir(CURRICULUM_DIR):
        for name in sorted(os.listdir(CURRICULUM_DIR)):
            if not name.endswith(".json"):
                continue
            data = load_json(os.path.join(CURRICULUM_DIR, name))
            if isinstance(data, dict) and "units" not in data and all(
                isinstance(k, str) and isinstance(v, str) for k, v in data.items()
            ):
                hand.update(data)

    missing_ref = load_json(MISSING_GLOSSES_REF) or {}
    return hand, missing_ref


def traditional_to_simplified() -> dict[str, str]:
    if not os.path.exists(HANZI_DB):
        return {}
    conn = sqlite3.connect(HANZI_DB)
    try:
        rows = conn.execute(
            "SELECT traditional, simplified FROM dict WHERE traditional <> simplified"
        ).fetchall()
    finally:
        conn.close()
    return {t: s for t, s in rows}


def collect_effective_words() -> list[dict[str, str]]:
    """Reproduce the exact effective gloss & source resolution of 08_build_content_db.py."""
    data = load_json(VOCAB_JSON)
    if not data:
        raise SystemExit(f"ERROR: missing {VOCAB_JSON}")
    words = data["words"] if isinstance(data, dict) else data

    hand_glosses, missing_glosses = load_hand_and_missing_glosses()
    t2s = traditional_to_simplified()

    human_bg: dict[str, list[str]] = {}
    bg_data = load_json(BG_GLOSS)
    if bg_data:
        for word, glosses in bg_data.items():
            if isinstance(glosses, list) and glosses:
                human_bg[word] = glosses

    machine_bg: dict[str, str] = {}
    human_bg_combined: dict[str, str] = {}
    translations = load_json(BG_TRANSLATIONS)
    if translations:
        for word, entry in translations.items():
            if isinstance(entry, dict) and entry.get("gloss"):
                if entry.get("source") == "human":
                    human_bg[word] = [entry["gloss"]]
                elif entry.get("source") == "human+machine":
                    human_bg_combined[word] = entry["gloss"]
                else:
                    machine_bg[word] = entry["gloss"]

    if t2s:
        for source in (human_bg, human_bg_combined, machine_bg):
            for word in list(source):
                simplified = t2s.get(word)
                if simplified and simplified not in source:
                    source[simplified] = source.pop(word)

    effective: list[dict[str, str]] = []
    for w in words:
        hanzi = w.get("hanzi")
        if not hanzi:
            continue
        if hanzi in hand_glosses:
            gloss_bg = hand_glosses[hanzi]
            source = "human"
        elif hanzi in human_bg_combined:
            gloss_bg = human_bg_combined[hanzi]
            source = "human+machine"
        else:
            gloss_bg = (w.get("gloss_bg") or "").strip()
            if gloss_bg:
                source = "human"
            elif human_bg.get(hanzi):
                gloss_bg = human_bg[hanzi][0]
                source = "human"
            elif hanzi in machine_bg:
                gloss_bg = machine_bg[hanzi]
                source = "machine"
            elif hanzi in missing_glosses:
                gloss_bg = missing_glosses[hanzi]
                source = "human"
            else:
                gloss_bg = ""
                source = ""

        effective.append({
            "hanzi": hanzi,
            "hsk_level": str(w.get("hsk_level") or ""),
            "pos": (w.get("pos") or "").strip(),
            "gloss_en": w.get("gloss_en") or "",
            "gloss_bg": gloss_bg,
            "gloss_source": source,
        })
    return effective


def collect_all_sentences() -> list[str]:
    """Collect all unique Bulgarian sentences from sentences.json and grammar.json."""
    out: list[str] = []
    seen: set[str] = set()

    def add(raw: str) -> None:
        c = clean_bg_text(raw)
        if c and c not in seen:
            seen.add(c)
            out.append(c)

    # 1. Grammar examples (including filled missing translations).
    missing_g = load_json(MISSING_GRAMMAR_EX_REF) or {}
    g_data = load_json(GRAMMAR_JSON)
    if g_data:
        entries = g_data.get("entries") if isinstance(g_data, dict) else g_data
        for e in entries or []:
            if e.get("category") == "Grammar index":
                continue
            for ex in e.get("examples") or []:
                bg = (ex.get("bg") or "").strip()
                if not bg:
                    zh_clean = strip_leaked_english_zh(ex.get("zh") or "")
                    bg = missing_g.get(zh_clean, "")
                if bg:
                    add(bg)

    # 2. Tatoeba sentences with Bulgarian translation.
    s_data = load_json(SENTENCES_JSON)
    if s_data:
        entries = s_data.get("sentences") if isinstance(s_data, dict) else s_data
        for e in entries or []:
            bgs = e.get("translations_bg") or []
            if bgs and bgs[0]:
                add(bgs[0])

    return out


# ----------------------------------------------------------------------- main


def record_form_lemmas(
    form_lemmas: dict[str, set[tuple[str, str]]],
    tokens: list[dict[str, Any]],
) -> None:
    """Mine verified (surface_form -> lemma, upos) entries from parsed tokens."""
    for tok in tokens:
        upos = tok.get("upos") or ""
        if upos in ("PUNCT", "SYM", "X", ""):
            continue
        form = strip_stress((tok.get("text") or "").strip().lower())
        lemma = clean_bg_lemma(tok.get("lemma") or "").lower()
        if not form or not lemma or form == lemma:
            continue
        if len(form) < 2 or len(lemma) < 2:
            continue
        if not CYRILLIC_WORD_RE.match(form) or not CYRILLIC_WORD_RE.match(lemma):
            continue
        form_lemmas.setdefault(form, set()).add((lemma, upos))


def clean_cached_sentences_and_mine_forms(
    sentences_out: dict[str, Any],
    form_lemmas: dict[str, set[tuple[str, str]]],
) -> int:
    """Strip any legacy BulTreeBank -(се)/-(си) markers from cached sentence tokens
    and re-mine all verified (form -> lemma, upos) pairs from them."""
    cleaned_toks = 0
    for entry in sentences_out.values():
        if not isinstance(entry, dict):
            continue
        toks = entry.get("t") or []
        for t in toks:
            if not isinstance(t, list) or len(t) < 3:
                continue
            raw_lem = t[1] or ""
            clean_lem = clean_bg_lemma(raw_lem)
            if clean_lem != raw_lem:
                t[1] = clean_lem
                cleaned_toks += 1
            upos = t[2] or ""
            if upos in ("PUNCT", "SYM", "X", ""):
                continue
            form = strip_stress((t[0] or "").strip().lower())
            lem_lc = clean_lem.lower()
            if (
                form
                and lem_lc
                and form != lem_lc
                and len(form) >= 2
                and len(lem_lc) >= 2
                and CYRILLIC_WORD_RE.match(form)
                and CYRILLIC_WORD_RE.match(lem_lc)
            ):
                form_lemmas.setdefault(form, set()).add((lem_lc, upos))
    return cleaned_toks


def save_enrichment(
    out_path: str,
    meta: dict[str, Any],
    words_out: dict[str, Any],
    sentences_out: dict[str, Any],
    form_lemmas: dict[str, set[tuple[str, str]]],
) -> None:
    tmp = out_path + ".tmp"
    payload = {
        "meta": meta,
        "words": words_out,
        "sentences": sentences_out,
        "form_lemmas": {
            form: sorted([list(pair) for pair in pairs])
            for form, pairs in sorted(form_lemmas.items())
        },
    }
    with open(tmp, "w", encoding="utf-8") as fh:
        json.dump(payload, fh, ensure_ascii=False, separators=(",", ":"))
    os.replace(tmp, out_path)


def main() -> int:
    ap = argparse.ArgumentParser(
        description="Enrich hanzi-bg with Bulgarian lemmas, POS, and parses via bg-nlp-app"
    )
    ap.add_argument("--url", default=DEFAULT_URL, help="bg-nlp-app base URL")
    ap.add_argument("--resume", action="store_true", help="reuse cached parses in data/bg_nlp_enrichment.json")
    ap.add_argument("--limit-sentences", type=int, default=0, help="parse at most N sentences (0 = all)")
    ap.add_argument("--skip-inflections", action="store_true", help="skip core inflection expansion")
    ap.add_argument("--checkpoint-every", type=int, default=8000, help="checkpoint interval for sentences")
    args = ap.parse_args()

    client = BgNlpClient(args.url)
    try:
        health = client.health()
    except (urllib.error.URLError, OSError) as exc:
        print(f"ERROR: cannot reach bg-nlp-app at {args.url}: {exc}")
        print("Start the Bulgarian NLP server first:")
        print('  cd "C:\\Users\\IPP\\Documents\\Projects\\Bulgarian word analysis and full-sentence parsing"')
        print("  .venv\\Scripts\\python.exe app.py")
        return 1

    print(
        f"Connected to bg-nlp-app {health.get('version')} at {args.url} "
        f"({health.get('model')})",
        flush=True,
    )

    existing: dict[str, Any] = {}
    if args.resume and os.path.exists(OUT_JSON):
        existing = load_json(OUT_JSON) or {}
        print(
            f"Resuming from cache: {len(existing.get('words', {})):,} words, "
            f"{len(existing.get('sentences', {})):,} sentences",
            flush=True,
        )

    words = collect_effective_words()
    print(f"Collected {len(words):,} effective vocabulary words", flush=True)

    form_lemmas: dict[str, set[tuple[str, str]]] = {}
    for form, pairs in (existing.get("form_lemmas") or {}).items():
        clean_form = strip_stress(form.strip().lower())
        if not clean_form:
            continue
        for p in pairs:
            clean_lem = clean_bg_lemma(p[0]).lower()
            if clean_lem and clean_lem != clean_form and CYRILLIC_WORD_RE.match(clean_lem):
                form_lemmas.setdefault(clean_form, set()).add((clean_lem, p[1]))

    cached_words = existing.get("words") or {}
    words_to_parse: list[dict[str, str]] = []
    words_out: dict[str, Any] = {}
    for w in words:
        h = w["hanzi"]
        cw = cached_words.get(h)
        needs_reparse = True
        if args.resume and isinstance(cw, dict):
            raw_lem = cw.get("bg_lemma") or ""
            has_refl = "-(се)" in raw_lem or "-(си)" in raw_lem
            has_empty_all = bool(w["gloss_bg"].strip()) and not cw.get("bg_all_lemmas")
            has_cap_machine = (
                w["gloss_source"] == "machine"
                and not _english_has_proper_noun(w["gloss_en"])
                and any(
                    p.strip()[:1].isupper()
                    for p in re.split(r"[/;]", cw.get("gloss_bg_clean") or w["gloss_bg"])
                    if p.strip()
                )
            )
            if not has_refl and not has_empty_all and not has_cap_machine:
                words_out[h] = cw
                needs_reparse = False
        if needs_reparse:
            words_to_parse.append(w)

    # 1. Parse gloss senses for any words not cleanly cached.
    sense_texts: list[str] = []
    for w in words_to_parse:
        for sense in split_bg_gloss_senses(w["gloss_bg"], w["gloss_source"]):
            sense_texts.append(sense)
            stripped = clean_bg_text(PAREN_RE.sub("", sense))
            if stripped and stripped != sense:
                sense_texts.append(stripped)

    if sense_texts:
        print(
            f"Parsing Bulgarian gloss senses ({len(set(sense_texts)):,} unique "
            f"for {len(words_to_parse):,} words) ...",
            flush=True,
        )
        parsed_senses = parse_texts_batched(
            client, sense_texts, max_batch=45, max_chars=3400, progress_label="glosses"
        )
        for toks in parsed_senses.values():
            record_form_lemmas(form_lemmas, toks)
        for w in words_to_parse:
            words_out[w["hanzi"]] = extract_word_enrichment(
                gloss_bg=w["gloss_bg"],
                gloss_en=w["gloss_en"],
                gloss_source=w["gloss_source"],
                existing_pos=w["pos"],
                parsed_map=parsed_senses,
            )

    filled_pos = sum(
        1 for w in words if not w["pos"] and (words_out.get(w["hanzi"]) or {}).get("pos_filled")
    )
    cleaned_machine = sum(
        1 for w in words if (words_out.get(w["hanzi"]) or {}).get("gloss_bg_clean")
    )

    print(
        f"Words enriched: {len(words_out):,} | filled missing POS: {filled_pos:,} | "
        f"cleaned machine glosses: {cleaned_machine:,}",
        flush=True,
    )

    # 2. Parse all unique Bulgarian sentences (grammar examples + Tatoeba).
    all_sentences = collect_all_sentences()
    if args.limit_sentences > 0:
        all_sentences = all_sentences[: args.limit_sentences]

    sentences_out: dict[str, Any] = dict(existing.get("sentences") or {})
    if sentences_out:
        n_cleaned = clean_cached_sentences_and_mine_forms(sentences_out, form_lemmas)
        if n_cleaned:
            print(
                f"Cleaned {n_cleaned:,} BulTreeBank -(се)/-(си) markers in cached sentences "
                f"(form_lemmas now {len(form_lemmas):,})",
                flush=True,
            )
    todo_sentences = [s for s in all_sentences if s not in sentences_out]
    print(
        f"Sentences: {len(all_sentences):,} total, {len(sentences_out):,} cached, "
        f"{len(todo_sentences):,} to parse",
        flush=True,
    )

    meta = {
        "url": args.url,
        "server_version": health.get("version"),
        "model": health.get("model"),
        "model_license": health.get("model_license"),
        "generated_at": time.strftime("%Y-%m-%dT%H:%M:%S%z"),
    }

    chunk_size = max(1000, args.checkpoint_every)
    for start in range(0, len(todo_sentences), chunk_size):
        chunk = todo_sentences[start : start + chunk_size]
        label = f"sentences {start + 1}-{start + len(chunk)}"
        parsed_chunk = parse_texts_batched(
            client, chunk, max_batch=45, max_chars=3600, progress_label=label
        )
        for text, toks in parsed_chunk.items():
            record_form_lemmas(form_lemmas, toks)
            sentences_out[text] = {
                "q": score_sentence_quality(text, toks),
                "t": compact_tokens(toks),
            }
        save_enrichment(OUT_JSON, meta, words_out, sentences_out, form_lemmas)
        print(
            f"  checkpoint saved ({len(sentences_out):,} sentences, "
            f"{len(form_lemmas):,} inflected forms)",
            flush=True,
        )

    # 3. Expand & BulTreeBank-verify inflections for core HSK 1-4 lemmas so
    #    offline dictionary search catches every standard noun/adj/verb form.
    if not args.skip_inflections:
        core_pairs: set[tuple[str, str]] = set()
        for w in words:
            if w["hsk_level"] in ("1", "2", "3", "4"):
                info = words_out.get(w["hanzi"]) or {}
                lem = info.get("bg_lemma") or ""
                upos = info.get("bg_upos") or ""
                if lem and upos in ("NOUN", "ADJ", "VERB"):
                    core_pairs.add((lem, upos))

        cand_to_expected: dict[str, set[tuple[str, str]]] = {}
        for lem, upos in sorted(core_pairs):
            for cand in generate_bg_inflection_candidates(lem, upos):
                cand_to_expected.setdefault(cand, set()).add((lem, upos))

        cands_to_verify = [
            c for c in sorted(cand_to_expected) if c not in form_lemmas
        ]
        print(
            f"Verifying {len(cands_to_verify):,} core HSK 1-4 inflection candidates "
            f"via bg-nlp-app ...",
            flush=True,
        )
        parsed_cands = parse_texts_batched(
            client, cands_to_verify, max_batch=50, max_chars=3000, progress_label="inflections"
        )
        verified_added = 0
        for cand, toks in parsed_cands.items():
            non_p = [t for t in toks if (t.get("upos") or "") not in ("PUNCT", "SYM")]
            if len(non_p) != 1:
                continue
            tok = non_p[0]
            recognized_lem = clean_bg_lemma(tok.get("lemma") or "").lower()
            recognized_upos = tok.get("upos") or ""
            expected = cand_to_expected.get(cand, set())
            if any(recognized_lem == exp_lem for exp_lem, _ in expected):
                form_lemmas.setdefault(cand, set()).add((recognized_lem, recognized_upos))
                verified_added += 1
        print(f"  BulTreeBank-verified new core inflections: {verified_added:,}", flush=True)

    meta["counts"] = {
        "words": len(words_out),
        "filled_pos": filled_pos,
        "cleaned_machine_glosses": cleaned_machine,
        "sentences": len(sentences_out),
        "form_lemmas": len(form_lemmas),
        "http_requests": client.requests_made,
    }
    save_enrichment(OUT_JSON, meta, words_out, sentences_out, form_lemmas)
    print(f"Wrote {OUT_JSON} ({os.path.getsize(OUT_JSON):,} bytes)", flush=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
