"""Publica uma versão do sFoto, como o `publish-app` do sHub: Release `vX.Y.Z` com `sFoto.apk`, `app_manifest.json`
e `app_manifest.json.sig` (ECDSA P-256, chave privada em C:\\dev\\.secrets\\sfoto-manifest-signing.pem). O app confere a
assinatura com as chaves de `config/manifest_public_key.txt` antes de oferecer a atualização.

Uso (Git Bash, na raiz do repositório): python tools/publicar.py "o que mudou"
Antes: suba versionCode e versionName em app/build.gradle.kts e faça o commit. Só com OK do usuário.
"""
from __future__ import annotations

import base64
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

from cryptography.exceptions import InvalidSignature
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec

REPO = Path(__file__).resolve().parent.parent
CHAVE = Path(os.environ.get("SFOTO_MANIFEST_KEY", "C:/dev/.secrets/sfoto-manifest-signing.pem"))
PUBLICAS = REPO / "config" / "manifest_public_key.txt"
SDK = Path(os.environ.get("ANDROID_HOME", "C:/Users/conta/AppData/Local/Android/Sdk"))
PACOTE = "br.saile.sfoto"
SAIDA = REPO / "release"


def rodar(cmd: list[str], **kw) -> subprocess.CompletedProcess:
    print("$", " ".join(cmd))
    return subprocess.run(cmd, cwd=REPO, check=True, **kw)


def build_tools() -> Path:
    pastas = sorted((SDK / "build-tools").iterdir(), key=lambda p: [int(x) for x in re.findall(r"\d+", p.name)])
    return pastas[-1]


def canonical(obj: dict) -> bytes:
    """O mesmo JSON canônico do sHub: chaves em ordem, sem espaços, UTF-8."""
    return json.dumps(obj, ensure_ascii=False, sort_keys=True, separators=(",", ":")).encode("utf-8")


def chaves_publicas() -> list[str]:
    linhas = (l.strip() for l in PUBLICAS.read_text(encoding="utf-8").splitlines())
    return [l for l in linhas if l and not l.startswith("#")]  # mesmo critério do build.gradle.kts


def assinar(body: bytes) -> str:
    if not CHAVE.exists():
        sys.exit(f"chave de publicação ausente: {CHAVE} (restaure o backup; NÃO gere outra)")
    sk = serialization.load_pem_private_key(CHAVE.read_bytes(), password=None)
    pub = base64.b64encode(sk.public_key().public_bytes(
        serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo)).decode()
    if pub not in chaves_publicas():
        sys.exit(f"{CHAVE} não corresponde a nenhuma chave de {PUBLICAS}; publicação abortada")
    sig = sk.sign(body, ec.ECDSA(hashes.SHA256()))
    try:  # confere como o app confere
        sk.public_key().verify(sig, body, ec.ECDSA(hashes.SHA256()))
    except InvalidSignature:
        sys.exit("a assinatura do manifesto não confere")
    return base64.b64encode(sig).decode()


def main() -> None:
    sys.stdout.reconfigure(encoding="utf-8")  # console do Windows (cp1252) não imprime "→"
    notas = sys.argv[1] if len(sys.argv) > 1 else ""
    if subprocess.run(["git", "status", "--porcelain"], cwd=REPO, capture_output=True, text=True).stdout.strip():
        sys.exit("há mudanças sem commit")
    if subprocess.run(["git", "branch", "--show-current"], cwd=REPO, capture_output=True, text=True).stdout.strip() != "main":
        sys.exit("publique a partir do main")

    gradlew = str(REPO / ("gradlew.bat" if os.name == "nt" else "gradlew"))
    rodar([gradlew, "--no-daemon", "-q", ":app:testDebugUnitTest", ":app:lintDebug", ":app:assembleRelease"])
    apk = REPO / "app/build/outputs/apk/release/app-release.apk"
    if not apk.exists():
        sys.exit("sem app-release.apk: faltam as variáveis SFOTO_* de assinatura?")

    bt = build_tools()
    badge = subprocess.run([str(bt / "aapt.exe"), "dump", "badging", str(apk)], capture_output=True, text=True, check=True).stdout
    m = re.search(r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'", badge)
    if not m or m.group(1) != PACOTE:
        sys.exit("APK inválido")
    certs = subprocess.run([str(bt / "apksigner.bat"), "verify", "--print-certs", str(apk)], capture_output=True, text=True).stdout
    if "CN=sFoto, O=Saile Repo" not in certs:
        sys.exit("o APK não está assinado com a chave do sFoto")
    with zipfile.ZipFile(apk) as zf:
        if zf.testzip():
            sys.exit("APK corrompido")

    versao = m.group(3)
    tag = f"v{versao}"
    if subprocess.run(["git", "rev-parse", "-q", "--verify", f"refs/tags/{tag}"], cwd=REPO, capture_output=True).returncode == 0:
        sys.exit(f"a tag {tag} já existe: suba a versão")

    dados = {"package": PACOTE, "versionCode": int(m.group(2)), "versionName": versao,
             "size": apk.stat().st_size, "sha256": hashlib.sha256(apk.read_bytes()).hexdigest()}
    body = canonical(dados)
    sig = assinar(body)
    if SAIDA.exists():
        shutil.rmtree(SAIDA)
    SAIDA.mkdir()
    shutil.copyfile(apk, SAIDA / "sFoto.apk")   # nome fixo: o app baixa releases/download/vX.Y.Z/sFoto.apk
    (SAIDA / "app_manifest.json").write_bytes(body)
    (SAIDA / "app_manifest.json.sig").write_text(sig, encoding="ascii")

    rodar(["git", "tag", "-a", tag, "-m", f"sFoto {versao} (sha256 {dados['sha256'][:12]})"])
    rodar(["git", "push", "origin", "main", f"refs/tags/{tag}"])
    texto = (notas + "\n\n" if notas else "") + (
        "Instalar: baixe o sFoto.apk abaixo. Quem já tem o sFoto 1.0.1 ou mais novo recebe o aviso no próprio app.")
    rodar(["gh", "release", "create", tag, str(SAIDA / "sFoto.apk"), str(SAIDA / "app_manifest.json"),
           str(SAIDA / "app_manifest.json.sig"), "--verify-tag", "--latest", "--title", f"sFoto {versao}", "--notes", texto])
    print(f"Publicado sFoto {versao} (versionCode {dados['versionCode']}).")


if __name__ == "__main__":
    main()
