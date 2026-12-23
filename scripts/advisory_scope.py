"""Reviewed runtime inputs for CVE-2026-59414. Never refresh digests automatically."""
import hashlib
from zipfile import ZipFile

PACKAGE = "org.springframework.boot:spring-boot-autoconfigure"
ADVISORY = "GHSA-qrf8-rpgm-gx6r"
REVIEWED = {
    "lib": "dec1b34596f06a60ec3e6776479dbbc3429bd9d294df879a0211657f1b4c5699",
    "classes": "5fd1a8bd819fd4db6e9319b6b2e645a606f54d58f20d6f4360a817ba79e7ff28",
}


def digests(jar):
    # Exclude outer ZIP timestamps. Include actual library bytes and all resources.
    result = {}
    for group in ("lib", "classes"):
        names = sorted(n for n in jar.namelist()
                       if n.startswith(f"BOOT-INF/{group}/") and not n.endswith("/"))
        lines = [n + " " + hashlib.sha256(jar.read(n)).hexdigest() for n in names]
        result[group] = hashlib.sha256("\n".join(lines).encode()).hexdigest()
    return result


def matches(path, config, package, version, advisory):
    if (package, version, advisory) != (PACKAGE, "3.5.16", ADVISORY):
        return False
    with ZipFile(path) as jar:
        names = jar.namelist()
        if len(names) != len(set(names)) or digests(jar) != REVIEWED:
            return False
        if "BOOT-INF/lib/spring-boot-autoconfigure-3.5.16.jar" not in names:
            return False
        if jar.read("BOOT-INF/classes/application.yml") != config:
            return False
        if b"web-application-type: none" not in config or b"stdio: true" not in config:
            return False
        classes = [n for n in names if n.startswith("BOOT-INF/classes/") and n.endswith(".class")]
        if not classes or any(n.startswith(("BOOT-INF/lib/spring-web", "BOOT-INF/lib/spring-security",
                                            "BOOT-INF/lib/spring-boot-starter-web")) for n in names):
            return False
        for name in classes:
            code = jar.read(name)
            if any(marker in code for marker in (b"EndpointRequest", b"PathRequest",
                                                 b"org/springframework/security/")):
                return False
        return True
