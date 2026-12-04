"""Utilidades para registrar resultados y actualizar el informe Markdown."""

from __future__ import annotations

import json
import time
from dataclasses import asdict, dataclass, field
from datetime import datetime, timezone
from pathlib import Path
from typing import Any


def now_iso() -> str:
    return datetime.now(timezone.utc).astimezone().isoformat(timespec="seconds")


@dataclass
class CaseResult:
    id: str
    name: str
    status: str  # PASS | FAIL | SKIP
    detail: str = ""
    evidence: str = ""
    duration_ms: int = 0


@dataclass
class SuiteResult:
    suite: str
    tipo: str
    base_url: str
    started_at: str = field(default_factory=now_iso)
    finished_at: str = ""
    cases: list[CaseResult] = field(default_factory=list)
    notes: list[str] = field(default_factory=list)

    def add(
        self,
        case_id: str,
        name: str,
        ok: bool | None,
        detail: str = "",
        evidence: str = "",
        duration_ms: int = 0,
    ) -> None:
        status = "SKIP" if ok is None else ("PASS" if ok else "FAIL")
        self.cases.append(CaseResult(case_id, name, status, detail, evidence, duration_ms))

    def skip(self, case_id: str, name: str, reason: str) -> None:
        self.add(case_id, name, None, reason)

    def finish(self) -> "SuiteResult":
        self.finished_at = now_iso()
        return self

    @property
    def summary(self) -> dict[str, int]:
        total = len(self.cases)
        passed = sum(1 for c in self.cases if c.status == "PASS")
        failed = sum(1 for c in self.cases if c.status == "FAIL")
        skipped = sum(1 for c in self.cases if c.status == "SKIP")
        return {
            "total": total,
            "passed": passed,
            "failed": failed,
            "skipped": skipped,
        }

    def to_dict(self) -> dict[str, Any]:
        data = asdict(self)
        data["summary"] = self.summary
        return data

    def write_json(self, path: Path) -> None:
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(
            json.dumps(self.to_dict(), ensure_ascii=False, indent=2),
            encoding="utf-8",
        )

    def markdown_table(self) -> str:
        lines = [
            "| ID | Caso | Resultado | Detalle |",
            "|---|---|---|---|",
        ]
        icon = {"PASS": "✅ PASS", "FAIL": "❌ FAIL", "SKIP": "⚠️ SKIP"}
        for case in self.cases:
            detail = (case.detail or "").replace("|", "\\|").replace("\n", " ")
            lines.append(
                f"| {case.id} | {case.name} | {icon.get(case.status, case.status)} | {detail} |"
            )
        return "\n".join(lines)


def load_suite(path: Path) -> dict[str, Any] | None:
    if not path.exists():
        return None
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (json.JSONDecodeError, OSError):
        return None


def replace_block(report_path: Path, start: str, end: str, content: str) -> bool:
    """Reemplaza el contenido entre dos marcadores. Devuelve True si actualizó."""
    if not report_path.exists():
        return False
    text = report_path.read_text(encoding="utf-8")
    if start not in text or end not in text:
        return False
    before = text.split(start, 1)[0]
    after = text.split(end, 1)[1]
    report_path.write_text(before + start + "\n" + content.strip() + "\n" + end + after, encoding="utf-8")
    return True


class Timer:
    def __init__(self) -> None:
        self.start = time.perf_counter()

    @property
    def ms(self) -> int:
        return int((time.perf_counter() - self.start) * 1000)
