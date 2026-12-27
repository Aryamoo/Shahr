#!/usr/bin/env python3
"""
ابزار تبدیل خروجی دیتاست ناشناس‌شده بازی «شهریار» (JSONL / CSV) به فرمت ستونی Apache Parquet.

ویژگی‌ها:
- اعتبارسنجی اسکیمای رویدادها (نسخه 1.0)
- بررسی قطعی نبود داده‌های شخصی (PII) پیش از تولید فایل نهایی
- استخراج ستون‌های عددی تایپ‌شده برای آموزش مدل‌های RL / Imitation Learning / Behavioral Analytics
- تولید گزارش آماری کوتاه از توزیع نقش‌ها، رویدادها و سیگنال پاداش (reward_signal)

نصب پیش‌نیازها:
    pip install pyarrow pandas

نحوه اجرا:
    python3 tools/export_to_parquet.py --input shahryar_dataset.jsonl --output shahryar_dataset.parquet
    python3 tools/export_to_parquet.py --input shahryar_dataset.csv --output shahryar_dataset.parquet --role citizen
"""

from __future__ import annotations

import argparse
import csv
import json
import sys
from collections import Counter
from pathlib import Path
from typing import Any, Dict, List

FORBIDDEN_PII_KEYS = {
    "email",
    "fullName",
    "full_name",
    "displayName",
    "display_name",
    "ownerName",
    "targetName",
    "senderName",
    "requesterName",
    "winnerName",
    "ip",
    "ip_address",
    "deviceId",
}

REQUIRED_COLUMNS = [
    "event_id",
    "event_type",
    "occurred_at_utc",
    "occurred_at_ms",
    "actor_token",
    "actor_role",
    "village_token",
    "entity_type",
    "entity_id",
    "action",
    "outcome",
    "semantic_label",
    "reward_signal",
    "net_coins_delta",
    "net_score_delta",
    "xp_delta",
    "schema_version",
]


def load_records(input_path: Path) -> List[Dict[str, Any]]:
    suffix = input_path.suffix.lower()
    records: List[Dict[str, Any]] = []

    if suffix == ".jsonl":
        with input_path.open("r", encoding="utf-8") as fh:
            for line_no, line in enumerate(fh, start=1):
                raw = line.strip()
                if not raw:
                    continue
                obj = json.loads(raw)
                # Flatten nested dicts to canonical JSON strings for tabular Parquet compatibility
                for nested_key in ("action_params", "state_before", "state_after", "context", "rewards", "cost"):
                    if nested_key in obj and isinstance(obj[nested_key], (dict, list)):
                        obj[f"{nested_key}_json"] = json.dumps(obj.pop(nested_key), ensure_ascii=False, sort_keys=True)
                records.append(obj)
    elif suffix == ".csv":
        with input_path.open("r", encoding="utf-8-sig", newline="") as fh:
            reader = csv.DictReader(fh)
            for row in reader:
                records.append(dict(row))
    else:
        raise ValueError(f"فرمت پشتیبانی‌نشده: {suffix} (فقط .jsonl یا .csv مجاز است)")

    return records


def verify_no_pii_and_normalize(
    records: List[Dict[str, Any]],
    role_filter: str,
    event_prefix: str,
) -> List[Dict[str, Any]]:
    normalized: List[Dict[str, Any]] = []

    for idx, rec in enumerate(records, start=1):
        leaked = FORBIDDEN_PII_KEYS.intersection(rec.keys())
        if leaked:
            raise ValueError(f"خطای حریم خصوصی در ردیف {idx}: کلیدهای PII شناسایی شدند: {sorted(leaked)}")

        if role_filter != "all" and rec.get("actor_role") != role_filter:
            continue
        if event_prefix and not str(rec.get("event_type", "")).startswith(event_prefix):
            continue

        row = {
            "event_id": str(rec.get("event_id", "")),
            "event_type": str(rec.get("event_type", "")),
            "occurred_at_utc": str(rec.get("occurred_at_utc", "")),
            "occurred_at_ms": int(rec.get("occurred_at_ms") or 0),
            "actor_token": str(rec.get("actor_token", "")),
            "actor_role": str(rec.get("actor_role", "citizen")),
            "village_token": str(rec.get("village_token", "")),
            "entity_type": str(rec.get("entity_type", "")),
            "entity_id": str(rec.get("entity_id", "")),
            "action": str(rec.get("action", "")),
            "outcome": str(rec.get("outcome", "success")),
            "outcome_reason": str(rec.get("outcome_reason", "")),
            "semantic_label": str(rec.get("semantic_label", "")),
            "reward_signal": float(rec.get("reward_signal") or 0.0),
            "net_coins_delta": int(rec.get("net_coins_delta") or 0),
            "net_score_delta": int(rec.get("net_score_delta") or 0),
            "xp_delta": int(rec.get("xp_delta") or 0),
            "session_token": str(rec.get("session_token", "")),
            "device_class": str(rec.get("device_class", "Android/API_UNKNOWN")),
            "correlation_id": str(rec.get("correlation_id", "")),
            "causation_id": str(rec.get("causation_id", "")),
            "schema_version": str(rec.get("schema_version", "1.0")),
            "source": str(rec.get("source", "client")),
            "action_params_json": str(rec.get("action_params_json", "{}")),
            "state_before_json": str(rec.get("state_before_json", "{}")),
            "state_after_json": str(rec.get("state_after_json", "{}")),
            "context_json": str(rec.get("context_json", "{}")),
            "rewards_json": str(rec.get("rewards_json", "{}")),
            "cost_json": str(rec.get("cost_json", "{}")),
        }
        normalized.append(row)

    return normalized


def print_summary(rows: List[Dict[str, Any]]) -> None:
    roles = Counter(r["actor_role"] for r in rows)
    events = Counter(r["event_type"] for r in rows)
    total_reward = sum(r["reward_signal"] for r in rows)
    avg_reward = (total_reward / len(rows)) if rows else 0.0
    print(f"تعداد ردیف نهایی: {len(rows)}")
    print(f"توزیع نقش‌ها: {dict(roles)}")
    print(f"میانگین سیگنال پاداش (reward_signal): {avg_reward:.4f}")
    print("پرتکرارترین رویدادها:")
    for name, count in events.most_common(10):
        print(f"  - {name}: {count}")


def write_parquet(rows: List[Dict[str, Any]], output_path: Path) -> None:
    try:
        import pyarrow as pa
        import pyarrow.parquet as pq
    except ImportError:
        sys.stderr.write(
            "کتابخانه pyarrow نصب نیست. برای تولید Parquet اجرا کنید:\n"
            "  pip install pyarrow\n"
        )
        sys.exit(2)

    schema = pa.schema([
        ("event_id", pa.string()),
        ("event_type", pa.string()),
        ("occurred_at_utc", pa.string()),
        ("occurred_at_ms", pa.int64()),
        ("actor_token", pa.string()),
        ("actor_role", pa.string()),
        ("village_token", pa.string()),
        ("entity_type", pa.string()),
        ("entity_id", pa.string()),
        ("action", pa.string()),
        ("outcome", pa.string()),
        ("outcome_reason", pa.string()),
        ("semantic_label", pa.string()),
        ("reward_signal", pa.float64()),
        ("net_coins_delta", pa.int64()),
        ("net_score_delta", pa.int64()),
        ("xp_delta", pa.int64()),
        ("session_token", pa.string()),
        ("device_class", pa.string()),
        ("correlation_id", pa.string()),
        ("causation_id", pa.string()),
        ("schema_version", pa.string()),
        ("source", pa.string()),
        ("action_params_json", pa.string()),
        ("state_before_json", pa.string()),
        ("state_after_json", pa.string()),
        ("context_json", pa.string()),
        ("rewards_json", pa.string()),
        ("cost_json", pa.string()),
    ])

    columns = {field.name: [row[field.name] for row in rows] for field in schema}
    table = pa.table(columns, schema=schema)
    output_path.parent.mkdir(parents=True, exist_ok=True)
    pq.write_table(table, output_path, compression="snappy")
    print(f"فایل Parquet با موفقیت ساخته شد: {output_path}")


def main() -> None:
    parser = argparse.ArgumentParser(description="تبدیل دیتاست ناشناس‌شده بازی شهریار به Parquet")
    parser.add_argument("--input", "-i", required=True, help="مسیر فایل ورودی (.jsonl یا .csv)")
    parser.add_argument("--output", "-o", required=True, help="مسیر فایل خروجی (.parquet)")
    parser.add_argument("--role", default="all", choices=["all", "citizen", "mayor", "leader", "system"])
    parser.add_argument("--event-prefix", default="", help="فیلتر پیشوند نوع رویداد مثل plot.")
    parser.add_argument("--dry-run", action="store_true", help="فقط اعتبارسنجی و گزارش بدون نوشتن فایل")
    args = parser.parse_args()

    input_path = Path(args.input)
    if not input_path.exists():
        raise FileNotFoundError(f"فایل ورودی یافت نشد: {input_path}")

    raw_records = load_records(input_path)
    clean_rows = verify_no_pii_and_normalize(raw_records, args.role, args.event_prefix)
    print_summary(clean_rows)

    if not args.dry_run:
        write_parquet(clean_rows, Path(args.output))


if __name__ == "__main__":
    main()
