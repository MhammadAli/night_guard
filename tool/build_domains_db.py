#!/usr/bin/env python3
"""Builds the pre-packaged read-only SQLite blocklist database from normalized text files."""

from __future__ import annotations

import os
import re
import sqlite3
from pathlib import Path

ASSETS_DIR = Path(__file__).resolve().parent.parent / "android" / "app" / "src" / "main" / "assets"
DB_PATH = ASSETS_DIR / "blocked_domains.db"

CATEGORIES = [
    ("adult", 1 << 0, "normalized_adult.txt"),
    ("drugs", 1 << 1, "normalized_drugs.txt"),
    ("gambling", 1 << 2, "normalized_gambling.txt"),
]

NON_ALNUM_RE = re.compile(r"[^a-z0-9]")


def build_database() -> None:
    domains: dict[str, int] = {}
    per_category_counts: dict[str, int] = {}

    for name, bit_flag, filename in CATEGORIES:
        source_path = ASSETS_DIR / filename
        if not source_path.exists():
            raise FileNotFoundError(f"Missing source blocklist file: {source_path}")

        count = 0
        with source_path.open("r", encoding="utf-8", errors="ignore") as handle:
            for line in handle:
                cleaned = NON_ALNUM_RE.sub("", line.strip().lower())
                if not cleaned:
                    continue
                domains[cleaned] = domains.get(cleaned, 0) | bit_flag
                count += 1
        per_category_counts[name] = count

    if not domains:
        raise RuntimeError("No domains were loaded from source files.")

    tmp_path = DB_PATH.with_suffix(".db.tmp")
    if tmp_path.exists():
        tmp_path.unlink()

    sorted_rows = sorted(domains.items(), key=lambda item: item[0])

    conn = sqlite3.connect(str(tmp_path))
    try:
        conn.execute("PRAGMA page_size = 4096;")
        conn.execute("PRAGMA journal_mode = OFF;")
        conn.execute("PRAGMA synchronous = OFF;")
        conn.execute("PRAGMA user_version = 1;")
        conn.execute(
            """
            CREATE TABLE blocked_domains (
                domain TEXT NOT NULL PRIMARY KEY,
                category_mask INTEGER NOT NULL
            ) WITHOUT ROWID;
            """
        )

        with conn:
            conn.executemany(
                "INSERT INTO blocked_domains (domain, category_mask) VALUES (?, ?);",
                sorted_rows,
            )

        conn.execute("VACUUM;")

        plan = conn.execute(
            "EXPLAIN QUERY PLAN SELECT category_mask FROM blocked_domains "
            "WHERE domain IN (?, ?) AND (category_mask & ?) != 0 LIMIT 1;",
            ("examplecom", "subexamplecom", 7),
        ).fetchall()
        print("Query plan:", plan)
    finally:
        conn.close()

    os.replace(tmp_path, DB_PATH)
    size_mb = DB_PATH.stat().st_size / (1024 * 1024)
    print(f"Built {DB_PATH.name}: {len(sorted_rows):,} unique domains ({size_mb:.2f} MB)")
    for name, count in per_category_counts.items():
        print(f"  - {name}: {count:,} entries")


if __name__ == "__main__":
    build_database()
