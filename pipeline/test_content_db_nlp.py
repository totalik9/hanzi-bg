"""Integration tests verifying BulTreeBank / bg-nlp-app enrichment in content.db."""

from __future__ import annotations

import json
import os
import sqlite3
import sys

import pytest

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from pinyin_utils import DATA  # noqa: E402

DB_PATH = os.path.join(DATA, "content.db")


@pytest.fixture(scope="module")
def conn():
    if not os.path.exists(DB_PATH):
        pytest.skip(f"{DB_PATH} not built")
    c = sqlite3.connect(f"file:{DB_PATH}?mode=ro", uri=True)
    c.row_factory = sqlite3.Row
    try:
        # Skip if database predates bg-nlp enrichment tables.
        tables = {
            r[0]
            for r in c.execute("SELECT name FROM sqlite_master WHERE type='table'")
        }
        if "bg_sentence_parse" not in tables:
            pytest.skip("content.db built before bg-nlp enrichment")
        yield c
    finally:
        c.close()


def test_every_word_has_bulgarian_gloss_and_pos(conn):
    total = conn.execute("SELECT COUNT(*) FROM words").fetchone()[0]
    with_bg = conn.execute("SELECT COUNT(*) FROM words WHERE TRIM(gloss_bg) != ''").fetchone()[0]
    with_pos = conn.execute("SELECT COUNT(*) FROM words WHERE TRIM(pos) != ''").fetchone()[0]
    with_lemma = conn.execute("SELECT COUNT(*) FROM words WHERE TRIM(bg_lemma) != ''").fetchone()[0]
    with_upos = conn.execute("SELECT COUNT(*) FROM words WHERE TRIM(bg_upos) != ''").fetchone()[0]

    assert total >= 10000
    assert with_bg == total, f"{total - with_bg} words still missing Bulgarian gloss"
    assert with_pos >= int(total * 0.99), f"only {with_pos}/{total} words have POS"
    assert with_lemma >= int(total * 0.99), f"only {with_lemma}/{total} words have bg_lemma"
    assert with_upos >= int(total * 0.99), f"only {with_upos}/{total} words have bg_upos"


def test_form_lemma_resolves_real_bulgarian_inflections(conn):
    expected = [
        ("книгите", "книга"),
        ("децата", "дете"),
        ("хората", "хора"),
        ("водата", "вода"),
        ("добри", "добър"),
        ("яде", "ям"),
        ("четох", "чета"),
    ]
    for form, lemma in expected:
        rows = [
            r[0]
            for r in conn.execute(
                "SELECT lemma FROM bg_form_lemma WHERE form = ?", (form,)
            )
        ]
        assert lemma in rows, f"bg_form_lemma missing {form!r} -> {lemma!r} (got {rows})"


def test_no_raw_bultreebank_reflexive_markers_in_lemmas(conn):
    bad_words = conn.execute(
        "SELECT COUNT(*) FROM words WHERE bg_lemma LIKE '%(%'"
    ).fetchone()[0]
    bad_lw = conn.execute(
        "SELECT COUNT(*) FROM bg_lemma_word WHERE lemma LIKE '%(%'"
    ).fetchone()[0]
    bad_fl = conn.execute(
        "SELECT COUNT(*) FROM bg_form_lemma WHERE lemma LIKE '%(%'"
    ).fetchone()[0]
    bad_sp = conn.execute(
        "SELECT COUNT(*) FROM bg_sentence_parse WHERE tokens_json LIKE '%-(се)%'"
    ).fetchone()[0]
    assert bad_words == 0, f"{bad_words} words still have raw -(се)/-(си) in bg_lemma"
    assert bad_lw == 0, f"{bad_lw} bg_lemma_word rows still have raw -(се)/-(си)"
    assert bad_fl == 0, f"{bad_fl} bg_form_lemma rows still have raw -(се)/-(си)"
    assert bad_sp == 0, f"{bad_sp} bg_sentence_parse rows still have raw -(се)"


def test_lemma_word_index_maps_core_bulgarian_lemmas_to_hanzi(conn):
    expected = [
        ("книга", "书"),
        ("човек", "人"),
        ("вода", "水"),
        ("чай", "茶"),
        ("ям", "吃"),
    ]
    for lemma, hanzi in expected:
        rows = [
            r[0]
            for r in conn.execute(
                "SELECT hanzi FROM bg_lemma_word WHERE lemma = ?", (lemma,)
            )
        ]
        assert hanzi in rows, f"bg_lemma_word missing {lemma!r} -> {hanzi!r}"


def test_word_examples_and_grammar_examples_have_sentence_parses(conn):
    ex_total = conn.execute(
        "SELECT COUNT(DISTINCT translation_bg) FROM word_example WHERE TRIM(translation_bg) != ''"
    ).fetchone()[0]
    ex_parsed = conn.execute(
        "SELECT COUNT(DISTINCT w.translation_bg) "
        "FROM word_example w JOIN bg_sentence_parse p ON p.text_bg = w.translation_bg"
    ).fetchone()[0]
    assert ex_total > 0
    assert ex_parsed == ex_total, f"word_example parses: {ex_parsed}/{ex_total}"

    # Verify grammar examples all have non-empty Bulgarian translations & parses.
    missing_bg = 0
    missing_parse = 0
    for (ex_json,) in conn.execute("SELECT examples FROM grammar"):
        for ex in json.loads(ex_json):
            bg = (ex.get("bg") or "").strip()
            if not bg:
                missing_bg += 1
            else:
                row = conn.execute(
                    "SELECT tokens_json FROM bg_sentence_parse WHERE text_bg = ?", (bg,)
                ).fetchone()
                if not row:
                    missing_parse += 1
                else:
                    toks = json.loads(row[0])
                    assert isinstance(toks, list) and len(toks) >= 1
    assert missing_bg == 0, f"{missing_bg} grammar examples still missing Bulgarian translation"
    assert missing_parse == 0, f"{missing_parse} grammar examples missing BulTreeBank parse"


def test_word_example_quality_penalizes_gibberish_and_cleans_spacing(conn):
    # "我" used to pick "ДИБС" as rank 0 before BulTreeBank quality scoring.
    top_wo = conn.execute(
        "SELECT translation_bg FROM word_example WHERE hanzi = '我' AND ord = 0"
    ).fetchone()
    assert top_wo is not None
    assert top_wo[0] != "ДИБС"

    # Stray space before period like "Ние знаем ." should be cleaned.
    bad_space = conn.execute(
        "SELECT COUNT(*) FROM word_example WHERE translation_bg LIKE '% .'"
    ).fetchone()[0]
    assert bad_space == 0, f"{bad_space} word_example rows still have space before period"
