"""Shared PEM/PKCS#7 helpers for SAS offline scripts (no dependencies beyond stdlib + openssl)."""
from __future__ import annotations

import hashlib
import re
import subprocess
import tempfile
from pathlib import Path


def normalize_pkcs7_pem(raw: bytes) -> bytes:
    """Fix wire-extracted PEM missing PEM armor dashes (B3 extract quirk)."""
    text = raw.decode("utf-8", errors="replace").strip()
    if not text.startswith("-----BEGIN PKCS7-----"):
        if text.startswith("BEGIN PKCS7"):
            text = "-----" + text
        else:
            text = "-----BEGIN PKCS7-----\n" + text
        if not text.endswith("-----"):
            if text.endswith("END PKCS7-----"):
                pass
            elif text.rstrip().endswith("END PKCS7"):
                text = text.rstrip()
                if not text.endswith("-----"):
                    text += "-----"
    if "-----END PKCS7-----" not in text:
        if text.endswith("-----END PKCS7"):
            text += "-----"
        elif "END PKCS7-----" in text and "-----END PKCS7-----" not in text:
            text = text.replace("END PKCS7-----", "-----END PKCS7-----", 1)
    if not text.endswith("\n"):
        text += "\n"
    return text.encode("utf-8")


def load_pem_bytes(path: Path | None = None, data: bytes | None = None) -> bytes:
    if data is None:
        data = path.read_bytes()
    if data.find(b"BEGIN PKCS7") >= 0:
        return normalize_pkcs7_pem(data)
    return data


def split_pem_certificates(pkcs7_pem: bytes) -> list[bytes]:
    text = pkcs7_pem.decode("utf-8", errors="replace")
    blocks = re.findall(
        r"-----BEGIN CERTIFICATE-----\n.*?\n-----END CERTIFICATE-----",
        text,
        re.DOTALL,
    )
    if blocks:
        return [b.encode("utf-8") for b in blocks]
    with tempfile.NamedTemporaryFile(suffix=".p7b", delete=False) as f:
        f.write(pkcs7_pem)
        tmp = f.name
    try:
        out = subprocess.check_output(
            ["openssl", "pkcs7", "-in", tmp, "-print_certs", "-outform", "PEM"],
            stderr=subprocess.STDOUT,
        )
        return split_pem_certificates(out)
    finally:
        Path(tmp).unlink(missing_ok=True)


def leaf_inventory(pkcs7_pem: bytes, label: str) -> list[dict]:
    leaves: list[dict] = []
    for index, block in enumerate(split_pem_certificates(pkcs7_pem)):
        with tempfile.NamedTemporaryFile(mode="wb", suffix=".pem", delete=False) as f:
            f.write(block)
            ctmp = f.name
        try:
            subject = _openssl(["openssl", "x509", "-in", ctmp, "-noout", "-subject"])
            issuer = _openssl(["openssl", "x509", "-in", ctmp, "-noout", "-issuer"])
            dates = _openssl(["openssl", "x509", "-in", ctmp, "-noout", "-dates"])
            serial = _openssl(["openssl", "x509", "-in", ctmp, "-noout", "-serial"])
            text = subprocess.check_output(
                ["openssl", "x509", "-in", ctmp, "-noout", "-text"],
                stderr=subprocess.STDOUT,
                text=True,
            )
            cn = _extract_cn(subject)
            sas_type = _sas_certificate_type(text)
            spki_der = subprocess.check_output(
                ["openssl", "pkey", "-pubin", "-outform", "DER"],
                input=subprocess.check_output(
                    ["openssl", "x509", "-in", ctmp, "-noout", "-pubkey"],
                ),
            )
            spki_sha = hashlib.sha256(spki_der).hexdigest()
            leaves.append(
                {
                    "bundle": label,
                    "index": index,
                    "cn": cn,
                    "sasCertificateType": sas_type,
                    "subject": subject.removeprefix("subject="),
                    "issuer": issuer.removeprefix("issuer="),
                    "serial": serial.removeprefix("serial=").lower(),
                    "notBefore": _date_line(dates, "notBefore"),
                    "notAfter": _date_line(dates, "notAfter"),
                    "spkiSha256": spki_sha,
                    "spkiSha256Prefix": spki_sha[:16],
                },
            )
        finally:
            Path(ctmp).unlink(missing_ok=True)
    return leaves


def _openssl(cmd: list[str]) -> str:
    return subprocess.check_output(cmd, stderr=subprocess.STDOUT, text=True).strip()


def _extract_cn(subject: str) -> str:
    match = re.search(r"CN\s*=\s*([^,/]+)", subject)
    return match.group(1).strip() if match else subject


def _date_line(dates: str, key: str) -> str:
    for line in dates.splitlines():
        if line.startswith(key + "="):
            return line.split("=", 1)[1].strip()
    return ""


def _x509_subject(pem_block: bytes) -> str:
    with tempfile.NamedTemporaryFile(mode="wb", suffix=".pem", delete=False) as f:
        f.write(pem_block)
        path = f.name
    try:
        return _openssl(["openssl", "x509", "-in", path, "-noout", "-subject"])
    finally:
        Path(path).unlink(missing_ok=True)


def _cert_der(pem_block: bytes) -> bytes:
    with tempfile.NamedTemporaryFile(mode="wb", suffix=".pem", delete=False) as f:
        f.write(pem_block)
        path = f.name
    try:
        return subprocess.check_output(["openssl", "x509", "-in", path, "-outform", "DER"])
    finally:
        Path(path).unlink(missing_ok=True)


def merge_bmw_cert(app_pem: bytes, bmw_pem: bytes) -> bytes | None:
    """Port of PemCertMerge.mergeBmwCert — APP without a4a_root-ca + BMW connection leaves."""
    app_blocks = split_pem_certificates(app_pem)
    bmw_blocks = split_pem_certificates(bmw_pem)
    app_filtered = [b for b in app_blocks if "a4a_root-ca" not in _x509_subject(b)]
    connection = [b for b in bmw_blocks if "connection" in _x509_subject(b).lower()]
    if not connection:
        return None
    seen: set[bytes] = set()
    merged_blocks: list[bytes] = []
    for block in app_filtered + connection:
        der = _cert_der(block)
        if der in seen:
            continue
        seen.add(der)
        merged_blocks.append(block)
    return _encode_pkcs7_pem(merged_blocks)


def _encode_pkcs7_pem(cert_blocks: list[bytes]) -> bytes:
    import base64

    lines = ["-----BEGIN PKCS7-----"]
    for block in cert_blocks:
        lines.append("-----BEGIN CERTIFICATE-----")
        der = _cert_der(block)
        b64 = base64.encodebytes(der).decode("ascii").strip()
        lines.append(b64)
        lines.append("-----END CERTIFICATE-----")
    lines.append("-----END PKCS7-----")
    return ("\n".join(lines) + "\n").encode("ascii")


def _sas_certificate_type(x509_text: str) -> str:
    match = re.search(r"SAS\.CertificateType[=:\s]+([A-Za-z0-9_]+)", x509_text)
    if match:
        return match.group(1).upper()
    if "APP_AUTH" in x509_text:
        return "APP_AUTH"
    if re.search(r"CertificateType[=:\s]+APP\b", x509_text):
        return "APP"
    cn = _extract_cn(x509_text)
    if "Connection" in cn:
        return "APP_AUTH"
    if "PIA_KML" in cn or "FeatureCertificate" in cn:
        return "APP"
    return "UNKNOWN"