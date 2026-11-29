"""App Store signing for the cloud build (copied from Pop or Keep), made fresh each run with the App Store Connect API.

  python ci_signing.py setup    create an Apple Distribution certificate + App Store profile,
                                install both, print PROFILE_NAME / PROFILE_UUID / CERT_ID / PROFILE_ID
                                to $GITHUB_ENV
  python ci_signing.py cleanup  delete the certificate and profile made by setup (always run)

Why: an automatically signed archive needs a development profile, which needs a registered
device. App Store builds don't, so we sign them manually with a distribution certificate
that lives only for this run (Apple allows only a few at a time).
Env: ASC_KEY_ID, ASC_ISSUER_ID, ASC_KEY_PATH, RUNNER_TEMP, GITHUB_ENV, GITHUB_RUN_ID
"""
import base64, json, os, plistlib, subprocess, sys, time, urllib.request
import jwt  # PyJWT

API = "https://api.appstoreconnect.apple.com/v1"
BUNDLE = "com.quranforwomenapp"
TMP = os.environ.get("RUNNER_TEMP", "/tmp")


def token():
    key = open(os.environ["ASC_KEY_PATH"]).read()
    now = int(time.time())
    return jwt.encode({"iss": os.environ["ASC_ISSUER_ID"], "iat": now, "exp": now + 900, "aud": "appstoreconnect-v1"},
                      key, algorithm="ES256", headers={"kid": os.environ["ASC_KEY_ID"], "typ": "JWT"})


def call(method, path, body=None):
    req = urllib.request.Request(API + path, method=method, data=json.dumps(body).encode() if body else None,
                                 headers={"Authorization": f"Bearer {token()}", "Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req, timeout=60) as r:
            raw = r.read()
            return json.loads(raw) if raw else {}
    except urllib.error.HTTPError as e:
        sys.exit(f"{method} {path} -> {e.code}: {e.read().decode()[:800]}")


def sh(*args, **kw):
    return subprocess.run(args, check=True, capture_output=True, text=True, **kw).stdout


def setup():
    run = os.environ.get("GITHUB_RUN_ID", str(int(time.time())))
    bundle = call("GET", f"/bundleIds?filter[identifier]={BUNDLE}&limit=5")["data"]
    bundle_id = next(b["id"] for b in bundle if b["attributes"]["identifier"] == BUNDLE)

    key, csr = f"{TMP}/dist.key", f"{TMP}/dist.csr"
    sh("openssl", "req", "-new", "-newkey", "rsa:2048", "-nodes", "-keyout", key, "-out", csr,
       "-subj", "/CN=Quran for Women CI/O=Quran for Women/C=US")
    csr_body = "".join(l for l in open(csr).read().splitlines() if "-----" not in l)
    cert = call("POST", "/certificates", {"data": {"type": "certificates",
                "attributes": {"certificateType": "DISTRIBUTION", "csrContent": csr_body}}})["data"]
    cert_id = cert["id"]
    der = f"{TMP}/dist.cer"
    open(der, "wb").write(base64.b64decode(cert["attributes"]["certificateContent"]))

    # Temporary keychain holding the key + certificate.
    kc, kcpw, p12pw = f"{TMP}/ci.keychain-db", "ci", "ci"
    sh("openssl", "x509", "-inform", "DER", "-in", der, "-out", f"{TMP}/dist.pem")
    p12 = ["openssl", "pkcs12", "-export", "-inkey", key, "-in", f"{TMP}/dist.pem", "-out", f"{TMP}/dist.p12",
           "-passout", f"pass:{p12pw}"]
    try:  # OpenSSL 3 needs -legacy for a p12 the macOS keychain can read; LibreSSL has no such flag.
        sh(*p12[:3], "-legacy", *p12[3:])
    except subprocess.CalledProcessError:
        sh(*p12)
    sh("security", "create-keychain", "-p", kcpw, kc)
    sh("security", "set-keychain-settings", "-lut", "21600", kc)
    sh("security", "unlock-keychain", "-p", kcpw, kc)
    sh("security", "import", f"{TMP}/dist.p12", "-k", kc, "-P", p12pw, "-T", "/usr/bin/codesign", "-T", "/usr/bin/security")
    sh("security", "set-key-partition-list", "-S", "apple-tool:,apple:,codesign:", "-s", "-k", kcpw, kc)
    existing = sh("security", "list-keychains", "-d", "user").split()
    sh("security", "list-keychains", "-d", "user", "-s", kc, *[k.strip('"') for k in existing])

    name = f"Quran for Women App Store CI {run}"
    prof = call("POST", "/profiles", {"data": {"type": "profiles",
                "attributes": {"name": name, "profileType": "IOS_APP_STORE"},
                "relationships": {"bundleId": {"data": {"type": "bundleIds", "id": bundle_id}},
                                  "certificates": {"data": [{"type": "certificates", "id": cert_id}]}}}})["data"]
    content = base64.b64decode(prof["attributes"]["profileContent"])
    uuid = prof["attributes"]["uuid"]
    for d in (os.path.expanduser("~/Library/MobileDevice/Provisioning Profiles"),
              os.path.expanduser("~/Library/Developer/Xcode/UserData/Provisioning Profiles")):
        os.makedirs(d, exist_ok=True)
        open(f"{d}/{uuid}.mobileprovision", "wb").write(content)

    with open(os.environ["GITHUB_ENV"], "a") as f:
        f.write(f"PROFILE_NAME={name}\nPROFILE_UUID={uuid}\nCERT_ID={cert_id}\nPROFILE_ID={prof['id']}\n")
    print("signing ready:", name, uuid)


def cleanup():
    for kind, var in (("profiles", "PROFILE_ID"), ("certificates", "CERT_ID")):
        i = os.environ.get(var)
        if i:
            try:
                call("DELETE", f"/{kind}/{i}")
                print("deleted", kind, i)
            except SystemExit as e:
                print("cleanup", kind, e)


if __name__ == "__main__":
    {"setup": setup, "cleanup": cleanup}[sys.argv[1]]()
