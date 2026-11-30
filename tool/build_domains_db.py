#!/usr/bin/env python3
"""Builds the pre-packaged gzipped read-only SQLite blocklist database."""

from __future__ import annotations

import gzip
import os
import re
import shutil
import sqlite3
import tempfile
from pathlib import Path

ASSETS_DIR = Path(__file__).resolve().parent.parent / "android" / "app" / "src" / "main" / "assets"
DB_PATH = ASSETS_DIR / "blocked_domains.db"
GZIP_PATH = ASSETS_DIR / "blocked_domains.db.gzip"
DB_USER_VERSION = 3

CATEGORIES = [
    ("adult", 1 << 0, "normalized_adult.txt"),
    ("drugs", 1 << 1, "normalized_drugs.txt"),
    ("gambling", 1 << 2, "normalized_gambling.txt"),
    ("dating", 1 << 3, "normalized_dating.txt"),
]

NON_ALNUM_RE = re.compile(r"[^a-z0-9]")

# Specific hyphenated domains kept verbatim (un-normalized) to prevent collisions with safe domains.
UNNORMALIZED_DOMAIN_EXCEPTIONS = {"g-oogle.com"}
LEGACY_COLLISION_REPLACEMENTS = {"googlecom": "g-oogle.com"}


def _normalize_domain_key(raw: str) -> str:
    lower = raw.strip().lower()
    if lower in UNNORMALIZED_DOMAIN_EXCEPTIONS:
        return lower
    cleaned = NON_ALNUM_RE.sub("", lower)
    return LEGACY_COLLISION_REPLACEMENTS.get(cleaned, cleaned)


def _load_existing_gzip_db(domains: dict[str, int]) -> int:
    if not GZIP_PATH.exists():
        return 0
    with gzip.open(GZIP_PATH, "rb") as gz_in:
        with tempfile.NamedTemporaryFile(suffix=".db", delete=False) as tf:
            shutil.copyfileobj(gz_in, tf)
            tmp_existing = Path(tf.name)
    try:
        conn = sqlite3.connect(str(tmp_existing))
        try:
            rows = conn.execute("SELECT domain, category_mask FROM blocked_domains;").fetchall()
            for domain, mask in rows:
                key = _normalize_domain_key(str(domain))
                if key:
                    domains[key] = domains.get(key, 0) | int(mask)
            return len(rows)
        finally:
            conn.close()
    finally:
        if tmp_existing.exists():
            tmp_existing.unlink()


def build_database() -> None:
    domains: dict[str, int] = {}
    per_category_counts: dict[str, int] = {}

    missing_sources = [filename for _, _, filename in CATEGORIES if not (ASSETS_DIR / filename).exists()]
    if missing_sources:
        existing_count = _load_existing_gzip_db(domains)
        if existing_count == 0:
            raise FileNotFoundError(
                f"Missing source blocklist files ({', '.join(missing_sources)}) and no existing {GZIP_PATH.name} to merge from."
            )
        print(f"Loaded {existing_count:,} existing rows from {GZIP_PATH.name} for incremental merge.")

    for name, bit_flag, filename in CATEGORIES:
        source_path = ASSETS_DIR / filename
        if not source_path.exists():
            continue

        count = 0
        with source_path.open("r", encoding="utf-8", errors="ignore") as handle:
            for line in handle:
                key = _normalize_domain_key(line)
                if not key:
                    continue
                domains[key] = domains.get(key, 0) | bit_flag
                count += 1
        per_category_counts[name] = count

    if not domains:
        raise RuntimeError("No domains were loaded from source files or existing database.")

    tmp_db_path = DB_PATH.with_suffix(".db.tmp")
    tmp_gz_path = GZIP_PATH.with_suffix(".gzip.tmp")
    for p in (tmp_db_path, tmp_gz_path):
        if p.exists():
            p.unlink()

    sorted_rows = sorted(domains.items(), key=lambda item: item[0])

    conn = sqlite3.connect(str(tmp_db_path))
    try:
        conn.execute("PRAGMA page_size = 4096;")
        conn.execute("PRAGMA journal_mode = OFF;")
        conn.execute("PRAGMA synchronous = OFF;")
        conn.execute(f"PRAGMA user_version = {DB_USER_VERSION};")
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
            ("examplecom", "subexamplecom", 15),
        ).fetchall()
        print("Query plan:", plan)
    finally:
        conn.close()

    with tmp_db_path.open("rb") as db_in, tmp_gz_path.open("wb") as raw_gz:
        with gzip.GzipFile(filename="", mode="wb", fileobj=raw_gz, compresslevel=9, mtime=0) as gz_out:
            shutil.copyfileobj(db_in, gz_out)

    os.replace(tmp_gz_path, GZIP_PATH)
    if tmp_db_path.exists():
        tmp_db_path.unlink()
    if DB_PATH.exists():
        DB_PATH.unlink()

    gz_size_mb = GZIP_PATH.stat().st_size / (1024 * 1024)
    print(f"Built {GZIP_PATH.name} (user_version={DB_USER_VERSION}): {len(sorted_rows):,} unique domains ({gz_size_mb:.2f} MB)")
    for name, count in per_category_counts.items():
        print(f"  - {name}: {count:,} entries")


if __name__ == "__main__":
    build_database()
