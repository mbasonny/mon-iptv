"""Tests hors ligne : filtres, exclusions, choix du meilleur flux, format M3U, analyse HLS."""
import re

from iptvbuild import build, checker, sources
from iptvbuild.sources import Stream

REGIONS_CFG = build.load_yaml("regions.yaml")
EXCL = build.load_yaml("exclusions.yaml")
META = {
    "regions": [{"code": "AFR", "countries": ["CM", "SN", "EG"]}, {"code": "EUR", "countries": ["FR"]},
                {"code": "MIDEAST", "countries": ["EG"]}, {"code": "AMER", "countries": ["US"]}],
    "channels_by_id": {
        "CRTV.cm": {"id": "CRTV.cm", "name": "CRTV", "country": "CM", "categories": ["general"]},
        "Adult.us": {"id": "Adult.us", "name": "X", "is_nsfw": True},
        "Closed.fr": {"id": "Closed.fr", "name": "Old", "closed": "2020-01-01"},
        "APlus.ci": {"id": "APlus.ci", "name": "A+ Ivoire", "network": "Canal+"},
    },
    "blocklist": [{"channel": "Blocked.fr"}],
    "countries": [{"code": "CM", "name": "Cameroon", "flag": "🇨🇲"}, {"code": "FR", "name": "France", "flag": "🇫🇷"}],
}
CAT = build.Catalog(META, REGIONS_CFG, EXCL)


def s(**kw):
    base = dict(url="https://ex.com/a.m3u8", name="Chaîne", status="ok", latency_ms=500)
    base.update(kw)
    return Stream(**base)


def test_region_first_match_wins():
    assert CAT.region(s(country="EG")) == "afrique"   # Afrique avant Moyen-Orient
    assert CAT.region(s(country="FR")) == "europe"
    assert CAT.region(s(country="ZZ")) == "international"


def test_exclusions():
    assert CAT.excluded(s(name="CANAL+ Sport")) == "bouquet payant"
    assert CAT.excluded(s(name="beIN Sports 1")) == "bouquet payant"
    assert CAT.excluded(s(name="Novelas TV")) == "bouquet payant"
    assert CAT.excluded(s(name="A+ Ivoire", channel_id="APlus.ci")) == "bouquet payant"
    assert CAT.excluded(s(channel_id="Adult.us")) == "adulte ou fermée"
    assert CAT.excluded(s(channel_id="Closed.fr")) == "adulte ou fermée"
    assert CAT.excluded(s(channel_id="Blocked.fr")) == "liste noire iptv-org"
    assert CAT.excluded(s(url="rtmp://x/y")) == "lien invalide"
    assert CAT.excluded(s(name="Pluto TV Novelas")) is None
    assert CAT.excluded(s(name="CRTV", channel_id="CRTV.cm")) is None


def test_best_stream_prefers_working_fast_hd():
    a = s(url="https://a/1.m3u8", channel_id="CRTV.cm", latency_ms=2500, height=1080)
    b = s(url="https://a/2.m3u8", channel_id="CRTV.cm", latency_ms=300, height=720)
    c = s(url="https://a/3.m3u8", channel_id="CRTV.cm", latency_ms=100, height=240)
    d = s(url="https://a/4.m3u8", channel_id="CRTV.cm", status="dead", latency_ms=10)
    e = s(url="https://a/5.m3u8", channel_id="CRTV.cm", status="geo", latency_ms=None)
    [best] = build.best_per_channel([a, b, c, d, e])
    assert best.url == "https://a/2.m3u8"


def test_geo_only_when_nothing_else_and_dead_dropped():
    g = s(channel_id="X.fr", status="geo", latency_ms=None)
    dead = s(url="https://b", channel_id="Y.fr", status="dead")
    chosen = build.best_per_channel([g, dead])
    assert [x.channel_id for x in chosen] == ["X.fr"]


def test_playlist_filters():
    cm = s(name="CRTV", country="CM", languages=["fra", "eng"], categories=["general"], height=1080)
    fr = s(name="France 24", country="FR", languages=["fra"], categories=["news"], height=720, status="geo")
    nov = s(name="Pluto TV Novelas", country="US", languages=["spa"], categories=["series"], height=480)
    assert build.matches(cm, {"countries": ["CM"]}, CAT)
    assert build.matches(cm, {"regions": ["afrique"], "languages": ["fra"]}, CAT)
    assert not build.matches(fr, {"regions": ["europe"]}, CAT)                 # geo exclu par défaut
    assert build.matches(fr, {"regions": ["europe"], "keep_geo": True}, CAT)
    assert build.matches(nov, {"name_regex": "novela|telenovela"}, CAT)
    assert not build.matches(nov, {"min_quality": 720}, CAT)
    assert build.matches(fr, {"categories": ["news", "business"], "keep_geo": True}, CAT)


def test_m3u_render_has_headers_and_vlc_options():
    x = s(name="CRTV", channel_id="CRTV.cm", country="CM", languages=["fra"], categories=["general"],
          logo="https://l/x.png", user_agent="UA/1", referrer="https://crtv.cm/", height=720)
    text = build.render_m3u([x], {"group_by": "category"}, CAT, {"CM": "Cameroun"}, ["https://epg/FR1.xml.gz"])
    lines = text.splitlines()
    assert lines[0].startswith('#EXTM3U x-tvg-url="https://epg/FR1.xml.gz"')
    assert 'group-title="Généralistes"' in lines[1] and 'tvg-id="CRTV.cm"' in lines[1]
    assert lines[1].endswith(",CRTV (720p)")
    assert "#EXTVLCOPT:http-user-agent=UA/1" in lines and "#EXTVLCOPT:http-referrer=https://crtv.cm/" in lines
    assert lines[-1] == x.url


def test_group_by_country_uses_french_name_and_flag():
    x = s(country="CM")
    assert build.group_of(x, "country", CAT, {"CM": "Cameroun"}) == "🇨🇲 Cameroun"


def test_parse_master_playlist():
    master = "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360\nlow.m3u8\n" \
             "#EXT-X-STREAM-INF:BANDWIDTH=4000000,RESOLUTION=1920x1080\nhi/index.m3u8\n"
    h, variant = checker.parse_master(master, "https://cdn.ex/live/master.m3u8")
    assert h == 1080 and variant == "https://cdn.ex/live/low.m3u8"


def test_parse_free_tv_m3u():
    text = '#EXTM3U\n#EXTINF:-1 tvg-logo="l.png" tvg-id="CRTV.cm" tvg-country="CM" group-title="Cameroon",CRTV Ⓖ\n' \
           'https://crtv/live.m3u8\n#EXTINF:-1 tvg-country="UK",Some YT\nhttps://www.youtube.com/watch?v=x\n'
    out = sources.parse_m3u(text, "free-tv", {"CM": ["fra", "eng"]}, META["channels_by_id"])
    assert len(out) == 1 and out[0].name == "CRTV" and out[0].channel_id == "CRTV.cm"
    assert out[0].labels == ["Geo-blocked"] and out[0].languages == ["fra", "eng"]


def test_normalize():
    assert sources.normalize("Télé Sud (720p) [Geo-blocked] HD") == "tele sud"
    assert re.fullmatch(r"[a-z0-9 ]+", sources.normalize("CRTV News!"))


def test_grace_keeps_recently_working_stream():
    import datetime as dt
    today = dt.date(2026, 12, 2)
    a = s(url="https://crtv/1.m3u8", channel_id="CRTV.cm", status="dead")
    b = s(url="https://old/2.m3u8", channel_id="Old.cm", status="dead")
    hist = {"https://crtv/1.m3u8": "2026-12-01", "https://old/2.m3u8": "2026-11-20"}
    assert build.apply_grace([a, b], hist, today) == 1
    assert a.status == "recent" and b.status == "dead"
    assert [x.url for x in build.best_per_channel([a, b])] == ["https://crtv/1.m3u8"]
    ok = s(url="https://new/3.m3u8", status="ok")
    h2 = build.update_history([ok], hist, today)
    assert "https://old/2.m3u8" not in h2 and h2["https://new/3.m3u8"] == "2026-12-02"


def test_app_json_written(tmp_path):
    import json
    pls = [{"file": "cameroun.m3u", "title": "Cameroun", "description": "CM", "count": 13,
            "url": "https://x/cameroun.m3u", "legacy": False, "qr": "<svg/>"},
           {"file": "playlist_afrique.m3u", "title": "Ancien", "description": "", "count": 9,
            "url": "https://x/playlist_afrique.m3u", "legacy": True, "qr": ""}]
    subs = [{"name": "CANAL+ Afrique", "includes": "A+", "where": "CM", "how": "app", "url": "https://c",
             "app_name": "myCANAL", "app_package": "com.canal.android.canal"},
            {"name": "StarTimes", "includes": "x", "where": "y", "how": "z", "url": "https://s",
             "app_name": "StarTimes ON"}]
    build.write_app_json(tmp_path, pls, {"updated": "2026-12-03 04:12 UTC"}, subs)
    idx = json.loads((tmp_path / "app" / "index.json").read_text())
    assert idx["updated"] == "2026-12-03 04:12 UTC"
    assert idx["playlists"] == [{"file": "cameroun.m3u", "title": "Cameroun", "description": "CM",
                                 "count": 13, "url": "https://x/cameroun.m3u"}]
    ab = json.loads((tmp_path / "app" / "abonnements.json").read_text())
    assert ab[0]["app_package"] == "com.canal.android.canal"
    assert ab[1]["app_package"] is None and ab[1]["app_name"] == "StarTimes ON"
    assert set(ab[1]) == {"name", "includes", "where", "how", "url", "app_name", "app_package"}


def test_free_channels_of_premium_brands_are_kept():
    for free in ("beIN SPORTS XTRA", "DAZN Darts x Pluto TV", "DAZN Combat", "Sky Sports News", "Mi Raza Canal Plus"):
        assert CAT.excluded(s(name=free)) is None, free
    for paid in ("beIN Sports 1", "Canal+ Sport", "Sky Cinema Uno", "DAZN 1"):
        assert CAT.excluded(s(name=paid)) == "bouquet payant", paid
