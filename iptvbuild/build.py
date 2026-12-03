"""Construit les playlists M3U et le site de mon-iptv.

    python -m iptvbuild.build --out site_dist            # complet (vérifie ~20 000 flux, 5 à 15 min)
    python -m iptvbuild.build --out site_dist --no-check # rapide, sans vérification (tests)
"""
from __future__ import annotations

import argparse
import asyncio
import datetime as dt
import json
import re
import shutil
import sys
from collections import Counter, defaultdict
from pathlib import Path
from urllib.parse import urlparse

import segno
import yaml

from . import checker, sources
from .sources import Stream

ROOT = Path(__file__).resolve().parent.parent
FR_COUNTRIES = "https://raw.githubusercontent.com/umpirsky/country-list/master/data/fr/country.json"


def load_yaml(name: str):
    return yaml.safe_load((ROOT / "config" / name).read_text(encoding="utf-8"))


# ---------------------------------------------------------------- filtres
class Catalog:
    def __init__(self, meta: dict, regions_cfg: dict, excl: dict):
        self.regions_cfg = regions_cfg
        self.country_region: dict[str, str] = {}
        iptv_regions = {r["code"]: set(r["countries"]) for r in meta.get("regions", [])}
        for key in regions_cfg["order"]:
            for code in regions_cfg["regions"][key]["iptv_org"]:
                for cc in iptv_regions.get(code, ()):
                    self.country_region.setdefault(cc, key)
        self.channels = meta.get("channels_by_id", {})
        self.blocked = {b["channel"] for b in meta.get("blocklist", [])}
        self.premium = [re.compile(p, re.I) for p in excl.get("premium_name_regex", [])]
        self.premium_allow = [re.compile(p, re.I) for p in excl.get("premium_allow_regex") or []]
        self.premium_net = {n.casefold() for n in excl.get("premium_networks", [])}
        self.blocked_domains = set(excl.get("blocked_domains") or [])
        self.country_names = {c["code"]: c["name"] for c in meta.get("countries", [])}
        self.flags = {c["code"]: c.get("flag", "") for c in meta.get("countries", [])}

    def region(self, s: Stream) -> str:
        return self.country_region.get(s.country or "", "international")

    def region_label(self, key: str) -> str:
        r = self.regions_cfg["regions"].get(key)
        return r["label"] if r else self.regions_cfg.get("fallback", "International")

    def excluded(self, s: Stream) -> str | None:
        """Raison d'exclusion, ou None si le flux est acceptable."""
        if not s.url.startswith(("http://", "https://")):
            return "lien invalide"
        if urlparse(s.url).hostname in self.blocked_domains:
            return "domaine bloqué"
        ch = self.channels.get(s.channel_id or "")
        if s.channel_id in self.blocked:
            return "liste noire iptv-org"
        if ch and (ch.get("is_nsfw") or ch.get("closed")):
            return "adulte ou fermée"
        if any(p.search(s.name) for p in self.premium_allow):
            return None
        if any(p.search(s.name) for p in self.premium):
            return "bouquet payant"
        nets = {(ch or {}).get("network") or ""} | set((ch or {}).get("owners") or [])
        if any(n.casefold() in self.premium_net for n in nets if n):
            return "bouquet payant"
        return None


def score(s: Stream) -> float:
    """Plus bas = meilleur : flux qui répond, rapide, en 720p/1080p, en HTTPS, diffusé 24 h sur 24."""
    if s.status not in ("ok", "geo", "unchecked", "recent"):
        return float("inf")
    base = {"ok": 0, "unchecked": 50_000, "geo": 100_000, "recent": 150_000}[s.status]
    h = s.height or s.quality
    res = 0 if h and 720 <= h <= 1080 else 300 if h and h > 1080 else 800 if h and h >= 480 else 1500 if h else 500
    return (base + (s.latency_ms or 3000) + res + (2500 if "Not 24/7" in s.labels else 0)
            + (0 if s.url.startswith("https://") else 150))


def dedupe(streams: list[Stream]) -> list[Stream]:
    by_url: dict[str, Stream] = {}
    for s in streams:  # iptv-org passe en premier : ses métadonnées sont plus riches
        by_url.setdefault(s.url, s)
    return list(by_url.values())


GRACE_DAYS = 3


def apply_grace(streams: list[Stream], history: dict, today: dt.date) -> int:
    """Stabilité : un flux qui marchait il y a moins de GRACE_DAYS jours reste dans la liste
    pendant une panne passagère (statut « recent »), pour que la chaîne ne disparaisse pas de la télé."""
    ok_keys = {s.key for s in streams if s.status in ("ok", "geo")}
    n = 0
    for s in streams:
        last = history.get(s.url)
        if s.status in ("dead", "timeout") and s.key not in ok_keys and last \
                and (today - dt.date.fromisoformat(last)).days <= GRACE_DAYS:
            s.status = "recent"
            n += 1
    return n


def update_history(streams: list[Stream], history: dict, today: dt.date) -> dict:
    keep = {u: d for u, d in history.items() if (today - dt.date.fromisoformat(d)).days <= GRACE_DAYS}
    keep.update({s.url: today.isoformat() for s in streams if s.status == "ok"})
    return keep


def best_per_channel(streams: list[Stream]) -> list[Stream]:
    groups: dict[str, list[Stream]] = defaultdict(list)
    for s in streams:
        groups[s.key].append(s)
    chosen = []
    for alts in groups.values():
        best = min(alts, key=score)
        if score(best) != float("inf"):
            best.alternatives = len(alts)  # type: ignore[attr-defined]
            chosen.append(best)
    return chosen


def matches(s: Stream, pl: dict, cat: Catalog) -> bool:
    if s.status == "geo" and not pl.get("keep_geo"):
        return False
    if pl.get("regions") and cat.region(s) not in pl["regions"]:
        return False
    if pl.get("countries") and (s.country or "") not in pl["countries"]:
        return False
    if pl.get("languages") and not set(s.languages) & set(pl["languages"]):
        return False
    if pl.get("categories") and not set(s.categories) & set(pl["categories"]):
        return False
    if pl.get("name_regex") and not re.search(pl["name_regex"], s.name, re.I):
        return False
    if pl.get("min_quality") and (s.height or s.quality or 0) < pl["min_quality"]:
        return False
    return True


# ---------------------------------------------------------------- écriture M3U
def esc_attr(v: str) -> str:
    return (v or "").replace('"', "'").replace("\n", " ").strip()


def group_of(s: Stream, by: str, cat: Catalog, fr_names: dict) -> str:
    labels = cat.regions_cfg
    if by == "region":
        return cat.region_label(cat.region(s))
    if by == "country":
        cc = s.country or ""
        name = fr_names.get(cc) or cat.country_names.get(cc) or "International"
        return f"{cat.flags.get(cc, '')} {name}".strip()
    if by == "category":
        return labels["categories"].get((s.categories or ["undefined"])[0], "Autres")
    if by == "language":
        return labels["languages"].get((s.languages or [""])[0], "Autres langues")
    return "Chaînes"


def render_m3u(items: list[Stream], pl: dict, cat: Catalog, fr_names: dict, epg: list[str]) -> str:
    head = "#EXTM3U"
    if epg:
        urls = ",".join(epg)
        head += f' x-tvg-url="{urls}" url-tvg="{urls}"'
    out = [head]
    rows = sorted(((group_of(s, pl.get("group_by", "region"), cat, fr_names), s) for s in items),
                  key=lambda gs: (gs[0].casefold(), sources.normalize(gs[1].name)))
    for group, s in rows:
        attrs = [f'tvg-id="{esc_attr(s.channel_id or "")}"', f'tvg-name="{esc_attr(s.name)}"']
        if s.logo:
            attrs.append(f'tvg-logo="{esc_attr(s.logo)}"')
        if s.country:
            attrs.append(f'tvg-country="{s.country}"')
        if s.languages:
            attrs.append(f'tvg-language="{";".join(s.languages[:3])}"')
        attrs.append(f'group-title="{esc_attr(group)}"')
        if s.user_agent:
            attrs.append(f'http-user-agent="{esc_attr(s.user_agent)}"')
        if s.referrer:
            attrs.append(f'http-referrer="{esc_attr(s.referrer)}"')
        h = s.height or s.quality
        title = s.name + (f" ({h}p)" if h else "")
        out.append(f"#EXTINF:-1 {' '.join(attrs)},{title}")
        if s.user_agent:
            out.append(f"#EXTVLCOPT:http-user-agent={s.user_agent}")
        if s.referrer:
            out.append(f"#EXTVLCOPT:http-referrer={s.referrer}")
        out.append(s.url)
    return "\n".join(out) + "\n"


# ---------------------------------------------------------------- site
def qr_svg(url: str) -> str:
    return segno.make(url, error="m").svg_inline(scale=4, border=2, dark="#0b1f4b")


APK_URL = "https://github.com/mbasonny/mon-iptv/releases/latest/download/mon-iptv.apk"
SUB_KEYS = ("name", "includes", "where", "how", "url", "app_name", "app_package")


def write_app_json(out: Path, pls: list[dict], stats: dict, subs: list[dict]) -> None:
    """Données lues par l'application Android (sans les anciens liens ni les QR codes)."""
    app = out / "app"
    app.mkdir(parents=True, exist_ok=True)
    index = {"updated": stats["updated"],
             "playlists": [{k: p[k] for k in ("file", "title", "description", "count", "url")}
                           for p in pls if not p.get("legacy")]}
    (app / "index.json").write_text(json.dumps(index, ensure_ascii=False), encoding="utf-8")
    (app / "abonnements.json").write_text(
        json.dumps([{k: sub.get(k) for k in SUB_KEYS} for sub in subs], ensure_ascii=False), encoding="utf-8")


def write_site(out: Path, cfg: dict, chosen: list[Stream], pl_counts: dict, stats: dict, cat: Catalog, fr_names: dict):
    base = cfg["base_url"].rstrip("/")
    pls = []
    for pl in cfg["playlists"]:
        url = f"{base}/{pl['file']}"
        pls.append({"file": pl["file"], "title": pl["title"], "description": pl.get("description", ""),
                    "count": pl_counts[pl["file"]], "url": url, "legacy": bool(pl.get("legacy")),
                    "qr": "" if pl.get("legacy") else qr_svg(url)})
    channels = [{
        "n": s.name, "l": s.logo or "", "c": s.country or "", "cn": fr_names.get(s.country or "") or cat.country_names.get(s.country or "", ""),
        "r": cat.region_label(cat.region(s)), "k": [cat.regions_cfg["categories"].get(k, k) for k in s.categories],
        "g": [cat.regions_cfg["languages"].get(x, x) for x in s.languages[:3]], "q": s.height or s.quality or 0,
        "ms": s.latency_ms or 0, "st": s.status, "u": s.url,
    } for s in sorted(chosen, key=lambda s: sources.normalize(s.name))]
    (out / "channels.json").write_text(json.dumps(channels, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    subs = load_yaml("abonnements.yaml")
    write_app_json(out, pls, stats, subs)
    data = {"playlists": pls, "stats": stats, "abonnements": subs, "base": base,
            "apk": APK_URL, "app_qr": qr_svg(APK_URL)}
    tpl = (ROOT / "site" / "index.html").read_text(encoding="utf-8")
    page = tpl.replace("/*__DATA__*/null", json.dumps(data, ensure_ascii=False).replace("</", "<\\/"))
    (out / "index.html").write_text(page, encoding="utf-8")
    (out / ".nojekyll").write_text("")


# ---------------------------------------------------------------- main
def main(argv=None) -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default="site_dist")
    ap.add_argument("--no-check", action="store_true", help="ne pas tester les flux (rapide)")
    ap.add_argument("--concurrency", type=int, default=80)
    ap.add_argument("--timeout", type=float, default=10)
    ap.add_argument("--repo-playlists", default="playlists", help="copie des .m3u versionnée dans le dépôt")
    args = ap.parse_args(argv)

    cfg, regions_cfg, excl = load_yaml("playlists.yaml"), load_yaml("regions.yaml"), load_yaml("exclusions.yaml")
    log = lambda *a: print(*a, flush=True)  # noqa: E731

    log("1/5 Sources…")
    streams, meta = sources.load_iptv_org()
    n_iptv = len(streams)
    try:
        free = sources.load_free_tv(meta)
    except Exception as e:  # une source en panne ne doit pas bloquer la mise à jour
        log("   Free-TV indisponible :", e)
        free = []
    streams = dedupe(streams + free)
    log(f"   iptv-org {n_iptv}, Free-TV {len(free)}, après dédoublonnage {len(streams)}")
    try:
        fr_names = json.loads(sources.fetch(FR_COUNTRIES))
    except Exception:
        fr_names = {}

    cat = Catalog(meta, regions_cfg, excl)
    reasons = Counter()
    kept = []
    for s in streams:
        r = cat.excluded(s)
        if r:
            reasons[r] += 1
        else:
            kept.append(s)
    log(f"2/5 Exclusions : {dict(reasons)} -> {len(kept)} flux à tester")

    if not args.no_check:
        log("3/5 Vérification des flux…")
        asyncio.run(checker.check_all(kept, args.concurrency, args.timeout,
                                      progress=lambda d, t: log(f"   {d}/{t}")))
    status = Counter(s.status for s in kept)
    log(f"   statuts : {dict(status)}")

    hist_path = ROOT / args.repo_playlists / "historique.json"
    today = dt.datetime.now(dt.timezone.utc).date()
    history = json.loads(hist_path.read_text()) if hist_path.exists() else {}
    if not args.no_check:
        log(f"   {apply_grace(kept, history, today)} flux gardés malgré une panne de moins de {GRACE_DAYS} jours")
        history = update_history(kept, history, today)
    chosen = best_per_channel(kept)
    log(f"4/5 {len(chosen)} chaînes retenues (meilleur flux par chaîne)")

    out = Path(args.out)
    if out.exists():
        shutil.rmtree(out)
    out.mkdir(parents=True)
    repo_pl = ROOT / args.repo_playlists
    repo_pl.mkdir(exist_ok=True)
    pl_counts = {}
    epg_cfg = cfg.get("epg", {})
    for pl in cfg["playlists"]:
        items = [s for s in chosen if matches(s, pl, cat)]
        epg = [cfg["epg_url"].format(code=c) for c in epg_cfg.get(pl["file"], [])]
        text = render_m3u(items, pl, cat, fr_names, epg)
        (out / pl["file"]).write_text(text, encoding="utf-8")
        target = ROOT / pl["file"] if pl.get("legacy") else repo_pl / pl["file"]
        target.write_text(text, encoding="utf-8")
        pl_counts[pl["file"]] = len(items)
        log(f"   {pl['file']:28} {len(items):6} chaînes")

    if not args.no_check:
        hist_path.write_text(json.dumps(history, sort_keys=True, indent=0), encoding="utf-8")
    stats = {
        "updated": dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%d %H:%M UTC"),
        "checked": not args.no_check, "candidates": len(kept), "channels": len(chosen),
        "status": dict(status), "excluded": dict(reasons),
        "sources": {"iptv-org": n_iptv, "Free-TV": len(free)},
        "regions": dict(Counter(cat.region_label(cat.region(s)) for s in chosen)),
    }
    (out / "stats.json").write_text(json.dumps(stats, ensure_ascii=False, indent=1), encoding="utf-8")
    (repo_pl / "stats.json").write_text(json.dumps({**stats, "playlists": pl_counts}, ensure_ascii=False, indent=1), encoding="utf-8")
    write_site(out, cfg, chosen, pl_counts, stats, cat, fr_names)
    log(f"5/5 Site écrit dans {out}/")
    if len(chosen) < 200 and not args.no_check:
        log("ERREUR : trop peu de chaînes, la publication est annulée par sécurité.")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
