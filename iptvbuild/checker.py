"""Vérification des flux : on garde ce qui répond, et on mesure la vitesse.

Pour un flux HLS (.m3u8) :
1. on télécharge la playlist maître (temps de réponse mesuré) ;
2. si c'est une playlist maître, on lit la meilleure résolution annoncée et on ouvre une variante
   pour s'assurer qu'elle contient bien des segments vidéo (un flux « mort en amont » répond souvent
   à la première requête mais renvoie une variante vide ou en erreur).
Autres formats : un code 200 avec un type vidéo suffit.

Statuts : ok | geo (401/403/451 : refusé depuis le pays du serveur, peut marcher ailleurs) | dead | timeout
"""
from __future__ import annotations

import asyncio
import re
import time
from urllib.parse import urljoin

import aiohttp

from .sources import Stream

DEFAULT_UA = ("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
              "(KHTML, like Gecko) Chrome/131.0 Safari/537.36")
MAX_BYTES = 512 * 1024
RES = re.compile(r"RESOLUTION=\d+x(\d+)")


def headers_for(s: Stream) -> dict:
    h = {"User-Agent": s.user_agent or DEFAULT_UA, "Accept": "*/*"}
    if s.referrer:
        h["Referer"] = s.referrer
    return h


def parse_master(text: str, base: str) -> tuple[int | None, str | None]:
    """Hauteur max annoncée et URL d'une variante à tester (la plus légère, la plus rapide à vérifier)."""
    lines = text.splitlines()
    best_h, variants = None, []
    for i, line in enumerate(lines):
        if line.startswith("#EXT-X-STREAM-INF"):
            m = RES.search(line)
            h = int(m.group(1)) if m else None
            if h and (best_h is None or h > best_h):
                best_h = h
            bw = re.search(r"BANDWIDTH=(\d+)", line)
            nxt = next((x.strip() for x in lines[i + 1:] if x.strip() and not x.startswith("#")), None)
            if nxt:
                variants.append((int(bw.group(1)) if bw else 0, urljoin(base, nxt)))
    variant = min(variants)[1] if variants else None
    return best_h, variant


async def _get(session: aiohttp.ClientSession, url: str, hdrs: dict, timeout: float):
    async with session.get(url, headers=hdrs, timeout=aiohttp.ClientTimeout(total=timeout, sock_connect=min(6, timeout)),
                           allow_redirects=True, ssl=False) as r:
        body = await r.content.read(MAX_BYTES) if r.status < 400 else b""
        return r.status, r.headers.get("Content-Type", ""), body, str(r.url)


async def check_one(session: aiohttp.ClientSession, s: Stream, timeout: float) -> None:
    hdrs = headers_for(s)
    t0 = time.perf_counter()
    try:
        status, ctype, body, final = await _get(session, s.url, hdrs, timeout)
        if status in (401, 403, 451):
            s.status = "geo"
            return
        if status >= 400:
            s.status = "dead"
            return
        text = body[:MAX_BYTES].decode("utf-8", "ignore")
        if text.lstrip().startswith("#EXTM3U"):
            if "#EXT-X-STREAM-INF" in text:
                s.height, variant = parse_master(text, final)
                if variant:
                    vs, _, vbody, _ = await _get(session, variant, hdrs, timeout)
                    if vs in (401, 403, 451):
                        s.status = "geo"
                        return
                    vtext = vbody.decode("utf-8", "ignore")
                    if vs >= 400 or "#EXTINF" not in vtext and "#EXT-X-TARGETDURATION" not in vtext:
                        s.status = "dead"
                        return
            elif "#EXTINF" not in text and "#EXT-X-TARGETDURATION" not in text:
                s.status = "dead"
                return
        elif not (ctype.startswith(("video/", "audio/", "application/octet-stream", "application/dash+xml"))
                  or "mpegurl" in ctype.lower() or body[:1] == b"G"):  # 0x47 = paquet MPEG-TS
            s.status = "dead"
            return
        s.status = "ok"
        s.latency_ms = int((time.perf_counter() - t0) * 1000)
    except asyncio.TimeoutError:
        s.status = "timeout"
    except Exception:  # DNS, SSL, connexion refusée, réponse invalide…
        s.status = "dead"


async def check_all(streams: list[Stream], concurrency: int = 80, timeout: float = 10, progress=None) -> None:
    loop = asyncio.get_running_loop()
    default_handler = loop.get_exception_handler()

    def quiet(lp, ctx):  # les domaines morts (DNS) sont attendus : pas de trace dans le journal
        import socket
        if isinstance(ctx.get("exception"), (socket.gaierror, OSError, asyncio.TimeoutError)):
            return
        if default_handler:
            default_handler(lp, ctx)
        else:
            lp.default_exception_handler(ctx)

    loop.set_exception_handler(quiet)
    conn = aiohttp.TCPConnector(limit=concurrency, limit_per_host=6, ttl_dns_cache=600)
    async with aiohttp.ClientSession(connector=conn) as session:
        sem = asyncio.Semaphore(concurrency)
        done = 0

        async def run(s: Stream, t: float):
            nonlocal done
            async with sem:
                await check_one(session, s, t)
            done += 1
            if progress and done % 500 == 0:
                progress(done, len(streams))

        await asyncio.gather(*(run(s, timeout) for s in streams))
        # deuxième chance, plus patiente, pour les échecs temporaires
        retry = [s for s in streams if s.status in ("timeout", "dead")]
        done = 0
        await asyncio.gather(*(run(s, timeout * 2) for s in retry))
