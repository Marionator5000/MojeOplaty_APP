#!/usr/bin/env python3
"""Tworzy latest.json dla pliku APK. Aplikacja odrzuci plik, jeśli cokolwiek się nie zgadza.

Użycie: latest_json.py PLIK.apk N ZMIANY.txt WYNIK.json
"""
import hashlib
import json
import pathlib
import sys

REPO = "https://github.com/Marionator5000/MojeOplaty_APP"


def nazwa_wersji(n: int) -> str:
    return f"{n // 1000}.{n % 1000:03d}"


def latest(apk: pathlib.Path, n: int, zmiany: str) -> dict:
    if n < 1:
        raise ValueError(f"zły numer: {n}")
    if not zmiany.strip():
        raise ValueError("brak opisu zmian")
    nazwa = nazwa_wersji(n)
    return {
        "versionCode": n,
        "versionName": nazwa,
        "url": f"{REPO}/releases/download/v{nazwa}/{apk.name}",
        "sha256": hashlib.sha256(apk.read_bytes()).hexdigest(),
        "zmiany": zmiany.strip(),
    }


if __name__ == "__main__":
    plik, numer, opis, wynik = sys.argv[1:]
    dane = latest(pathlib.Path(plik), int(numer), pathlib.Path(opis).read_text(encoding="utf-8"))
    pathlib.Path(wynik).write_text(json.dumps(dane, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
