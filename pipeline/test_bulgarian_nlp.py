"""Unit tests for pipeline/14_enrich_bulgarian_nlp.py."""

from __future__ import annotations

import json
import os
import sys
from importlib import import_module

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)

nlp_mod = import_module("14_enrich_bulgarian_nlp")


def test_clean_bg_text_fixes_spacing_before_punctuation():
    assert nlp_mod.clean_bg_text("Ние знаем .") == "Ние знаем."
    assert nlp_mod.clean_bg_text("  Те  имат  ,  да ! ") == "Те имат, да!"
    assert nlp_mod.clean_bg_text("") == ""


def test_clean_bg_lemma_strips_bultreebank_reflexive_markers():
    assert nlp_mod.clean_bg_lemma("ям-(се)") == "ям"
    assert nlp_mod.clean_bg_lemma("отивам-(си)") == "отивам"
    assert nlp_mod.clean_bg_lemma("запазвам-(се)") == "запазвам"
    assert nlp_mod.clean_bg_lemma("кни́га") == "книга"


def test_strip_leaked_english_from_grammar_examples():
    assert (
        nlp_mod.strip_leaked_english_zh(
            '我 看 见 了 。 We didn\'t say what "I" saw; you have to infer it.'
        )
        == "我 看 见 了 。"
    )
    assert (
        nlp_mod.strip_leaked_english_zh('听 着 ! "to listen and keep listening"')
        == "听 着 !"
    )
    assert (
        nlp_mod.strip_leaked_english_pinyin(
            "Wǒ yǐjīng bǎ xíngli ná le shànglái.I've already brought my luggage up."
        )
        == "Wǒ yǐjīng bǎ xíngli ná le shànglái."
    )


def test_score_sentence_quality_ranks_clean_above_garbled():
    clean_tokens = [
        {"text": "Аз", "lemma": "аз", "upos": "PRON", "head": 2, "deprel": "nsubj"},
        {"text": "чета", "lemma": "чета", "upos": "VERB", "head": 0, "deprel": "root"},
        {"text": "книга", "lemma": "книга", "upos": "NOUN", "head": 2, "deprel": "obj"},
        {"text": ".", "lemma": ".", "upos": "PUNCT", "head": 2, "deprel": "punct"},
    ]
    assert nlp_mod.score_sentence_quality("Аз чета книга.", clean_tokens) == 100

    caps_tokens = [
        {"text": "ДИБС", "lemma": "дибс", "upos": "X", "head": 0, "deprel": "root"},
    ]
    assert nlp_mod.score_sentence_quality("ДИБС", caps_tokens) < 50

    dup_tokens = [
        {"text": "Това", "lemma": "този", "upos": "DET", "head": 2, "deprel": "nsubj"},
        {"text": "е", "lemma": "съм", "upos": "AUX", "head": 0, "deprel": "root"},
        {"text": "книга", "lemma": "книга", "upos": "NOUN", "head": 2, "deprel": "obj"},
        {"text": "книга", "lemma": "книга", "upos": "NOUN", "head": 3, "deprel": "nmod"},
    ]
    assert nlp_mod.score_sentence_quality("Това е книга книга", dup_tokens) < 100


def test_normalize_machine_sense_preserves_propn_and_cleans_inflections():
    # Real proper noun stays capitalized.
    propn_tok = [{"text": "Пекин", "lemma": "Пекин", "upos": "PROPN", "feats": {}}]
    assert nlp_mod.normalize_machine_sense("Пекин", propn_tok, "Beijing") == "Пекин"

    # Bogus uppercase adverb lowercased.
    adv_tok = [{"text": "Често", "lemma": "често", "upos": "ADV", "feats": {}}]
    assert nlp_mod.normalize_machine_sense("Често", adv_tok, "frequently") == "често"

    # Definite singular machine noun -> lemma.
    noun_tok = [
        {
            "text": "Нормата",
            "lemma": "норма",
            "upos": "NOUN",
            "feats": {"Definite": "Def", "Gender": "Fem", "Number": "Sing"},
        }
    ]
    assert nlp_mod.normalize_machine_sense("Нормата", noun_tok, "norm") == "норма"

    # Feminine single-word machine adjective -> masculine lemma.
    adj_tok = [
        {
            "text": "Стабилна",
            "lemma": "стабилен",
            "upos": "ADJ",
            "feats": {"Definite": "Ind", "Gender": "Fem", "Number": "Sing"},
        }
    ]
    assert nlp_mod.normalize_machine_sense("Стабилна", adj_tok, "stable") == "стабилен"

    # Bare "Да разгледаме" -> 1sg lemma "разглеждам".
    verb_toks = [
        {"text": "Да", "lemma": "да", "upos": "AUX", "feats": {}},
        {"text": "разгледаме", "lemma": "разглеждам", "upos": "VERB", "feats": {"Person": "1", "Number": "Plur"}},
    ]
    assert nlp_mod.normalize_machine_sense("Да разгледаме", verb_toks, "to consider") == "разглеждам"

    # Bare reflexive "да се свържете" -> "свържа се".
    refl_toks = [
        {"text": "да", "lemma": "да", "upos": "AUX", "feats": {}},
        {"text": "се", "lemma": "се", "upos": "PRON", "feats": {}},
        {"text": "свържете", "lemma": "свържа", "upos": "VERB", "feats": {"Person": "2", "Number": "Plur"}},
    ]
    assert nlp_mod.normalize_machine_sense("да се свържете", refl_toks, "to connect") == "свържа се"


def test_extract_word_enrichment_fills_missing_pos_and_protects_human_glosses():
    parsed_map = {
        "книга": [
            {
                "text": "книга",
                "lemma": "книга",
                "upos": "NOUN",
                "head": 0,
                "deprel": "root",
                "feats": {"Gender": "Fem", "Number": "Sing", "Definite": "Ind"},
            }
        ],
        "Нормата": [
            {
                "text": "Нормата",
                "lemma": "норма",
                "upos": "NOUN",
                "head": 0,
                "deprel": "root",
                "feats": {"Gender": "Fem", "Number": "Sing", "Definite": "Def"},
            }
        ],
        "Стандарт": [
            {
                "text": "Стандарт",
                "lemma": "стандарт",
                "upos": "NOUN",
                "head": 0,
                "deprel": "root",
                "feats": {"Gender": "Masc", "Number": "Sing", "Definite": "Ind"},
            }
        ],
    }

    human = nlp_mod.extract_word_enrichment(
        gloss_bg="книга",
        gloss_en="book",
        gloss_source="human",
        existing_pos="",
        parsed_map=parsed_map,
    )
    assert human["bg_lemma"] == "книга"
    assert human["bg_upos"] == "NOUN"
    assert human["bg_pos_bg"] == "съществително име"
    assert human["bg_morph"] == "женски род"
    assert human["pos_filled"] == "n."
    assert human["gloss_bg_clean"] is None  # Human glosses are never mutated.

    machine = nlp_mod.extract_word_enrichment(
        gloss_bg="Нормата / Стандарт",
        gloss_en="norm/standard",
        gloss_source="machine",
        existing_pos="",
        parsed_map=parsed_map,
    )
    assert machine["bg_lemma"] == "норма"
    assert machine["bg_all_lemmas"] == ["норма", "стандарт"]
    assert machine["pos_filled"] == "n."
    assert machine["gloss_bg_clean"] == "норма / стандарт"


def test_parse_texts_batched_bisects_on_split_mismatch():
    class FakeClient:
        def __init__(self):
            self.requests_made = 0

        def parse(self, text: str):
            self.requests_made += 1
            sents = []
            for line in text.splitlines():
                # Simulate CLASSLA splitting a line containing "т.н." into 2 sentences.
                if "т.н." in line:
                    sents.append([{"id": 1, "text": "част1", "lemma": "част1", "upos": "NOUN", "head": 0, "deprel": "root"}])
                    sents.append([{"id": 1, "text": "част2", "lemma": "част2", "upos": "NOUN", "head": 0, "deprel": "root"}])
                else:
                    words = line.rstrip(".").split()
                    toks = [
                        {"id": i + 1, "text": w, "lemma": w.lower(), "upos": "NOUN", "head": 0, "deprel": "root"}
                        for i, w in enumerate(words)
                    ]
                    if line.endswith("."):
                        toks.append({"id": len(toks) + 1, "text": ".", "lemma": ".", "upos": "PUNCT", "head": 1, "deprel": "punct"})
                    sents.append(toks)
            return sents

    client = FakeClient()
    inputs = ["книга", "ябълка и т.н.", "вода", "човек"]
    out = nlp_mod.parse_texts_batched(client, inputs, max_batch=10)
    assert set(out.keys()) == set(inputs)
    assert [t["text"] for t in out["книга"]] == ["книга"]
    assert [t["text"] for t in out["вода"]] == ["вода"]
    assert [t["text"] for t in out["ябълка и т.н."]] == ["част1", "част2"]


def test_generate_bg_inflection_candidates():
    noun_cands = nlp_mod.generate_bg_inflection_candidates("книга", "NOUN")
    assert "книгата" in noun_cands
    assert "книги" in noun_cands
    assert "книгите" in noun_cands

    adj_cands = nlp_mod.generate_bg_inflection_candidates("голям", "ADJ")
    assert "голяма" in adj_cands
    assert "най-голям" in adj_cands

    verb_cands = nlp_mod.generate_bg_inflection_candidates("чета", "VERB")
    assert "четеш" in verb_cands
    assert "четох" in verb_cands


def test_reference_missing_fills_are_valid_bulgarian():
    with open(nlp_mod.MISSING_GLOSSES_REF, encoding="utf-8") as fh:
        glosses = json.load(fh)
    assert len(glosses) == 171
    for hanzi, bg in glosses.items():
        assert hanzi.strip()
        assert bg.strip()

    with open(nlp_mod.MISSING_GRAMMAR_EX_REF, encoding="utf-8") as fh:
        examples = json.load(fh)
    assert len(examples) == 52
    for zh, bg in examples.items():
        assert zh.strip()
        assert bg.strip()
