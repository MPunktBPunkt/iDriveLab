#!/usr/bin/env python3
"""
Offline RSA verify for BMW SAS signChallenge (B3 closure formula).

  digest_input = challenge XOR MD5(pad_u32_le)
  signed = RSA-4096 PKCS#1 v1.5 with MD5(digest_input)

Public key: APP_AUTH leaf from reference PKCS#7 (default: B3 Gate B wire bundle).
"""
from __future__ import annotations

import argparse
import hashlib
import subprocess
import sys
import tempfile
from pathlib import Path

SCRIPT_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(SCRIPT_DIR))
from sas_pem_utils import leaf_inventory, load_pem_bytes  # noqa: E402

# B3 / field closure: four-byte pad 02 00 00 00 (not LE u32 0x02000000 memory layout).
PAD_BYTES = bytes.fromhex("02000000")


def sas_digest_message(challenge: bytes) -> bytes:
    if len(challenge) != 16:
        raise ValueError(f"challenge must be 16 bytes, got {len(challenge)}")
    md5_pad = hashlib.md5(PAD_BYTES).digest()
    return bytes(a ^ b for a, b in zip(challenge, md5_pad))


def load_signature(path_or_hex: str) -> bytes:
    p = Path(path_or_hex)
    if p.is_file():
        raw = p.read_bytes()
        text = raw.decode("ascii", errors="ignore").strip()
        if all(c in "0123456789abcdefABCDEF \n\r\t" for c in text[: min(64, len(text))]):
            return bytes.fromhex("".join(text.split()))
        return raw
    return bytes.fromhex("".join(path_or_hex.split()))


def pick_app_auth_pubkey_pem(p7b: Path) -> bytes:
    from sas_pem_utils import split_pem_certificates  # noqa: WPS433

    pem = load_pem_bytes(path=p7b)
    leaves = leaf_inventory(pem, p7b.name)
    auth = next((x for x in leaves if x["sasCertificateType"] == "APP_AUTH"), None)
    if auth is None:
        raise SystemExit(f"No APP_AUTH leaf in {p7b}")
    blocks = split_pem_certificates(pem)
    if auth["index"] >= len(blocks):
        raise SystemExit("APP_AUTH index out of range in PEM")
    block = blocks[auth["index"]]
    return subprocess.check_output(
        ["openssl", "x509", "-pubkey", "-noout"],
        input=block,
    )


def verify_openssl(pub_pem: bytes, message: bytes, signature: bytes) -> bool:
    with tempfile.NamedTemporaryFile(mode="wb", delete=False) as pub_f:
        pub_f.write(pub_pem)
        pub_path = pub_f.name
    with tempfile.NamedTemporaryFile(mode="wb", delete=False) as msg_f:
        msg_f.write(message)
        msg_path = msg_f.name
    with tempfile.NamedTemporaryFile(mode="wb", delete=False) as sig_f:
        sig_f.write(signature)
        sig_path = sig_f.name
    try:
        subprocess.run(
            [
                "openssl",
                "dgst",
                "-md5",
                "-verify",
                pub_path,
                "-signature",
                sig_path,
                msg_path,
            ],
            check=True,
            capture_output=True,
            text=True,
        )
        return True
    except subprocess.CalledProcessError:
        return False
    finally:
        for path in (pub_path, msg_path, sig_path):
            Path(path).unlink(missing_ok=True)


def main() -> int:
    parser = argparse.ArgumentParser(description="Verify SAS signChallenge response vs B3 APP_AUTH key.")
    parser.add_argument("--challenge", required=True, help="16-byte challenge as 32 hex chars")
    parser.add_argument("--signature", required=True, help="512-byte signature file or hex string")
    parser.add_argument(
        "--p7b",
        type=Path,
        default=Path.home() / "idrive-lab/dist/b3-gateb-reference.p7b",
        help="PKCS#7 PEM with APP_AUTH public key (default: B3 reference)",
    )
    args = parser.parse_args()

    challenge = bytes.fromhex("".join(args.challenge.split()))
    signature = load_signature(args.signature)
    message = sas_digest_message(challenge)
    pub = pick_app_auth_pubkey_pem(args.p7b)

    print(f"challenge_sha256_prefix={hashlib.sha256(challenge).hexdigest()[:16]}")
    print(f"pad_bytes={PAD_BYTES.hex()} md5_pad_prefix={hashlib.md5(PAD_BYTES).hexdigest()[:16]}")
    print(f"xor_message_sha256_prefix={hashlib.sha256(message).hexdigest()[:16]}")
    print(f"signature_bytes={len(signature)} signature_sha256_prefix={hashlib.sha256(signature).hexdigest()[:16]}")
    print(f"reference_p7b={args.p7b}")

    ok = verify_openssl(pub, message, signature)
    print(f"rsa_verify_ok={ok}")
    if ok:
        print("claim=C-SAS-006-candidate: local OEM signature verifies against B3 APP_AUTH SPKI (LAB FACT pending audit)")
    return 0 if ok else 2


if __name__ == "__main__":
    raise SystemExit(main())