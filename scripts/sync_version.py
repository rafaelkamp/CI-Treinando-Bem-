#!/usr/bin/env python3
"""Sincroniza e incrementa a versão do app Android e do app web.

Regras:
- A fonte da verdade é app/build.gradle.kts (versionCode / versionName).
- Se a versão atual já for maior que a última release publicada (o autor já
  incrementou a versão na mudança), ela é apenas sincronizada com o app web.
- Caso contrário (houve modificação sem incremento de versão), o script
  incrementa versionCode em 1 e o último componente de versionName em 1,
  atualiza o app web e grava os outputs para o GitHub Actions.
"""

from __future__ import annotations

import argparse
import json
import os
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
GRADLE_FILE = ROOT / "app" / "build.gradle.kts"
WEB_PACKAGE_JSON = ROOT / "web" / "package.json"
WEB_PACKAGE_LOCK = ROOT / "web" / "package-lock.json"
WEB_VERSION_TS = ROOT / "web" / "src" / "version.ts"
WEB_PACKAGE_NAME = "treinando-bem-web"

VERSION_CODE_RE = re.compile(r"versionCode\s*=\s*(\d+)")
VERSION_NAME_RE = re.compile(r'versionName\s*=\s*"([^"]+)"')
TAG_RE = re.compile(r"^v?(?P<version>\d+(?:\.\d+)*)(?:-b(?P<build>\d+))?$", re.IGNORECASE)


def parse_parts(version: str) -> list[int]:
    match = re.search(r"\d+(?:\.\d+)*", version.strip())
    if not match:
        return []
    return [int(part) for part in match.group(0).split(".")]


def compare_parts(left: list[int], right: list[int]) -> int:
    size = max(len(left), len(right))
    for index in range(size):
        l_val = left[index] if index < len(left) else 0
        r_val = right[index] if index < len(right) else 0
        if l_val != r_val:
            return 1 if l_val > r_val else -1
    return 0


def bump_version_name(version_name: str) -> str:
    parts = version_name.strip().split(".")
    if not parts:
        return "1.0"
    last = parts[-1]
    digits = re.search(r"(\d+)$", last)
    if not digits:
        return version_name
    number = digits.group(1)
    bumped = str(int(number) + 1).zfill(len(number))
    parts[-1] = last[: digits.start()] + bumped
    return ".".join(parts)


def web_semver(version_name: str) -> str:
    parts = parse_parts(version_name)
    if not parts:
        return "0.0.0"
    while len(parts) < 3:
        parts.append(0)
    return ".".join(str(part) for part in parts[:3])


def parse_tag(tag: str) -> tuple[str, list[int], int] | None:
    clean = (tag or "").strip()
    if not clean:
        return None
    match = TAG_RE.match(clean)
    if not match:
        return None
    version = match.group("version")
    build = int(match.group("build")) if match.group("build") else 0
    return version, parse_parts(version), build


def read_versions() -> tuple[int, str]:
    text = GRADLE_FILE.read_text(encoding="utf-8")
    code_match = VERSION_CODE_RE.search(text)
    name_match = VERSION_NAME_RE.search(text)
    if not code_match or not name_match:
        raise SystemExit("Não foi possível ler versionCode/versionName de app/build.gradle.kts")
    return int(code_match.group(1)), name_match.group(1)


def write_gradle_version(version_code: int, version_name: str) -> None:
    text = GRADLE_FILE.read_text(encoding="utf-8")
    text, code_count = VERSION_CODE_RE.subn(f"versionCode = {version_code}", text, count=1)
    text, name_count = VERSION_NAME_RE.subn(f'versionName = "{version_name}"', text, count=1)
    if code_count != 1 or name_count != 1:
        raise SystemExit("Falha ao atualizar app/build.gradle.kts")
    GRADLE_FILE.write_text(text, encoding="utf-8", newline="\n")


def sync_web(version_name: str, version_code: int) -> bool:
    semver = web_semver(version_name)
    changed = False

    package_text = WEB_PACKAGE_JSON.read_text(encoding="utf-8")
    package_new = re.sub(
        r'("name":\s*"' + re.escape(WEB_PACKAGE_NAME) + r'",[^{}]*?"version":\s*")[^"]+(")',
        lambda m: m.group(1) + semver + m.group(2),
        package_text,
        count=1,
        flags=re.DOTALL,
    )
    if package_new == package_text and json.loads(package_text).get("version") != semver:
        raise SystemExit("Falha ao sincronizar web/package.json")
    if package_new != package_text:
        WEB_PACKAGE_JSON.write_text(package_new, encoding="utf-8", newline="\n")
        changed = True

    if WEB_PACKAGE_LOCK.exists():
        lock_text = WEB_PACKAGE_LOCK.read_text(encoding="utf-8")
        lock_new = re.sub(
            r'(\{\s*"name":\s*"' + re.escape(WEB_PACKAGE_NAME) + r'",\s*"version":\s*")[^"]+(")',
            lambda m: m.group(1) + semver + m.group(2),
            lock_text,
            count=1,
        )
        if lock_new == lock_text and json.loads(lock_text).get("version") != semver:
            raise SystemExit("Falha ao sincronizar o topo de web/package-lock.json")
        lock_new = re.sub(
            r'("packages":\s*\{\s*"":\s*\{\s*"name":\s*"' + re.escape(WEB_PACKAGE_NAME) + r'",\s*"version":\s*")[^"]+(")',
            lambda m: m.group(1) + semver + m.group(2),
            lock_new,
            count=1,
        )
        if lock_new != lock_text:
            WEB_PACKAGE_LOCK.write_text(lock_new, encoding="utf-8", newline="\n")
            changed = True

    version_ts = (
        "// Arquivo gerado por scripts/sync_version.py. Mantenha em sincronia com app/build.gradle.kts.\n"
        f"export const APP_VERSION_NAME = '{version_name}'\n"
        f"export const APP_VERSION_CODE = {version_code}\n"
    )
    current_ts = WEB_VERSION_TS.read_text(encoding="utf-8") if WEB_VERSION_TS.exists() else ""
    if current_ts != version_ts:
        WEB_VERSION_TS.write_text(version_ts, encoding="utf-8", newline="\n")
        changed = True

    return changed


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--latest-tag", default="", help="Tag da última release publicada (ex.: v1.03-b4)")
    parser.add_argument("--output", default=os.environ.get("GITHUB_OUTPUT", ""), help="Arquivo de outputs do GitHub Actions")
    args = parser.parse_args()

    current_code, current_name = read_versions()
    latest = parse_tag(args.latest_tag)
    print(f"Versão atual no repositório: {current_name} (build {current_code})")

    bumped = False
    final_code = current_code
    final_name = current_name

    if latest is None:
        print("Nenhuma release anterior encontrada; mantendo a versão atual do repositório.")
    else:
        last_version, last_parts, last_code = latest
        print(f"Última release publicada: {args.latest_tag} (versão {last_version}, build {last_code})")
        if current_code > last_code:
            print("A versão do repositório já é maior que a última release; mantendo a versão atual.")
        else:
            base_name = current_name if compare_parts(parse_parts(current_name), last_parts) > 0 else last_version
            final_name = bump_version_name(base_name)
            final_code = max(current_code, last_code) + 1
            bumped = True
            write_gradle_version(final_code, final_name)
            print(f"Versão incrementada para {final_name} (build {final_code}).")

    web_changed = sync_web(final_name, final_code)
    print(f"App web sincronizado: versão {web_semver(final_name)} (Android {final_name}, build {final_code}).")

    outputs = {
        "version_name": final_name,
        "version_code": str(final_code),
        "bumped": "true" if bumped else "false",
        "web_changed": "true" if web_changed else "false",
        "previous_tag": args.latest_tag or "",
        "web_version": web_semver(final_name),
    }
    if args.output:
        with open(args.output, "a", encoding="utf-8") as handle:
            for key, value in outputs.items():
                handle.write(f"{key}={value}\n")
    print("Outputs: " + json.dumps(outputs, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    sys.exit(main())
