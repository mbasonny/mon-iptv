"""Récupération et normalisation des sources gratuites et publiques.

Sources :
- iptv-org (https://github.com/iptv-org/iptv) : API JSON avec chaînes, flux, pays, langues, catégories
  et une liste noire juridique (contenus retirés sur demande des ayants droit, contenus adultes).
- Free-TV/IPTV (https://github.com/Free-TV/IPTV) : chaînes en clair sélectionnées à la main.
"""
from __future__ import annotations

import json
import re
import unicodedata
from dataclasses import dataclass, field
from urllib.request import Request, urlopen

API = "https://iptv-org.github.io/api/{}.json"
FREE_TV = "https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8"
UA = "mon-iptv-builder/2.0 (+https://github.com/mbasonny/mon-iptv)"


@dataclass
class Stream:
    url: str
    name: str
    channel_id: str | None = None      # id iptv-org (ex. CRTV.cm)
    feed: str | None = None
    country: str | None = None         # code ISO (CM)
    categories: list[str] = field(default_factory=list)
    languages: list[str] = field(default_factory=list)
    logo: str | None = None
    quality: int | None = None         # hauteur annoncée (720…)
    labels: list[str] = field(default_factory=list)
    user_agent: str | None = None
    referrer: str | None = None
    source: str = "iptv-org"
    # rempli par la vérification
    status: str = "unchecked"          # ok | geo | dead | timeout
    latency_ms: int | None = None
    height: int | None = None          # hauteur mesurée dans le flux maître

    @property
    def key(self) -> str:
        """Identifie une chaîne (et sa déclinaison) pour garder un seul flux par chaîne."""
        if self.channel_id:
            return f"{self.channel_id}@{self.feed or 'main'}"
        return f"{normalize(self.name)}|{self.country or ''}"


def normalize(text: str) -> str:
    text = unicodedata.normalize("NFKD", text or "").encode("ascii", "ignore").decode().casefold()
    text = re.sub(r"\((\d{3,4})p\)|\[.*?\]|\b(hd|sd|fhd|uhd|4k)\b", " ", text)
    return re.sub(r"[^a-z0-9]+", " ", text).strip()


def fetch(url: str, timeout: int = 90) -> bytes:
    with urlopen(Request(url, headers={"User-Agent": UA}), timeout=timeout) as r:  # noqa: S310 (URLs fixes)
        return r.read()


def fetch_json(name: str):
    return json.loads(fetch(API.format(name)))


def quality_to_int(q: str | None) -> int | None:
    m = re.match(r"(\d{3,4})[pi]", q or "")
    return int(m.group(1)) if m else None


def load_iptv_org() -> tuple[list[Stream], dict]:
    """Retourne les flux et les métadonnées (pays, régions, chaînes, liste noire)."""
    meta = {k: fetch_json(k) for k in ("channels", "feeds", "streams", "countries", "regions", "blocklist", "logos")}
    channels = {c["id"]: c for c in meta["channels"]}
    feeds = {(f["channel"], f["id"]): f for f in meta["feeds"]}
    main_feed = {f["channel"]: f for f in meta["feeds"] if f.get("is_main")}
    logos: dict[str, str] = {}
    for lg in meta["logos"]:  # préfère le logo de la chaîne (sans feed) le plus large
        if lg.get("feed") is None and lg["channel"] not in logos:
            logos[lg["channel"]] = lg["url"]
    country_langs = {c["code"]: c.get("languages", []) for c in meta["countries"]}

    out: list[Stream] = []
    for s in meta["streams"]:
        ch = channels.get(s.get("channel") or "")
        feed = feeds.get((s.get("channel"), s.get("feed"))) or (main_feed.get(s.get("channel")) if ch else None)
        country = ch["country"] if ch else None
        langs = (feed or {}).get("languages") or country_langs.get(country or "", [])
        out.append(Stream(
            url=s["url"].strip(),
            name=(ch["name"] if ch else s.get("title") or "").strip(),
            channel_id=ch["id"] if ch else None,
            feed=s.get("feed") or (feed or {}).get("id"),
            country=country,
            categories=list(ch.get("categories") or []) if ch else [],
            languages=list(langs),
            logo=logos.get(ch["id"]) if ch else None,
            quality=quality_to_int(s.get("quality")),
            labels=list(s.get("labels") or []),
            user_agent=s.get("user_agent"),
            referrer=s.get("referrer"),
        ))
    meta["channels_by_id"] = channels
    meta["country_langs"] = country_langs
    return out, meta


ATTR = re.compile(r'([\w-]+)="([^"]*)"')
FREE_TV_MARKS = re.compile(r"\s*[ⒶⒷⒸⒹⒺⒻⒼⒽⒾⒿⓀⓁⓂⓃⓄⓅⓆⓇⓈⓉⓊⓋⓌⓍⓎⓏ]+\s*")
ALIASES = {"UK": "GB"}


def parse_m3u(text: str, source: str, country_langs: dict, channels: dict) -> list[Stream]:
    out, info = [], None
    for line in text.splitlines():
        line = line.strip()
        if line.startswith("#EXTINF"):
            attrs = dict(ATTR.findall(line))
            info = (attrs, line.rsplit(",", 1)[-1])
        elif line and not line.startswith("#") and info:
            attrs, title = info
            info = None
            if "youtube.com" in line or "youtu.be" in line:
                continue  # les liens YouTube ne se lisent pas dans les apps IPTV
            cc = ALIASES.get((attrs.get("tvg-country") or "").upper(), (attrs.get("tvg-country") or "").upper()) or None
            cid = attrs.get("tvg-id") or None
            ch = channels.get(cid or "")
            out.append(Stream(
                url=line, name=FREE_TV_MARKS.sub(" ", title).strip(),
                channel_id=cid if ch else None,
                country=(ch or {}).get("country") or cc,
                categories=list((ch or {}).get("categories") or []),
                languages=list(country_langs.get((ch or {}).get("country") or cc or "", [])),
                logo=attrs.get("tvg-logo"), source=source,
                labels=["Geo-blocked"] if "Ⓖ" in title else [],
            ))
    return out


def load_free_tv(meta: dict) -> list[Stream]:
    return parse_m3u(fetch(FREE_TV).decode("utf-8", "replace"), "free-tv", meta["country_langs"], meta["channels_by_id"])
