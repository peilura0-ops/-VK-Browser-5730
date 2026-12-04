// Cloudflare Worker: validates public direct media URLs and follows ordinary redirects.
// Deploy as a separate Worker. This does NOT extract YouTube/VK webpage streams.
export default {
  async fetch(request) {
    const cors = { 'Access-Control-Allow-Origin': '*', 'Access-Control-Allow-Methods': 'GET, OPTIONS' };
    if (request.method === 'OPTIONS') return new Response(null, { headers: cors });
    const raw = new URL(request.url).searchParams.get('url');
    if (!raw) return new Response('Missing url parameter', { status: 400, headers: cors });
    let target;
    try { target = new URL(raw); } catch { return new Response('Invalid URL', { status: 400, headers: cors }); }
    if (target.protocol !== 'https:' && target.protocol !== 'http:') return new Response('Only HTTP/HTTPS links are allowed', { status: 400, headers: cors });
    if (['localhost', '127.0.0.1', '::1'].includes(target.hostname)) return new Response('Local addresses are not allowed', { status: 400, headers: cors });
    try {
      const response = await fetch(target.toString(), { method: 'GET', headers: { Range: 'bytes=0-0' }, redirect: 'follow' });
      const finalUrl = response.url || target.toString();
      const type = (response.headers.get('content-type') || '').toLowerCase();
      const finalPath = new URL(finalUrl).pathname.toLowerCase();
      if (finalPath.endsWith('.m3u8') || type.includes('mpegurl')) { response.body?.cancel(); return new Response('HLS playlist detected; this Nokia Java ME player may not support HLS.', { status: 415, headers: cors }); }
      const mediaExt = /\.(mp4|3gp|m4v|mov|webm)(\?|$)/i.test(finalUrl);
      if (!type.startsWith('video/') && !type.includes('octet-stream') && !mediaExt) { response.body?.cancel(); return new Response('This is a webpage or unsupported content, not a direct video file. YouTube/VK extraction is not provided.', { status: 415, headers: cors }); }
      response.body?.cancel();
      return new Response('OK\n' + finalUrl, { status: 200, headers: { ...cors, 'Content-Type': 'text/plain; charset=utf-8', 'Cache-Control': 'no-store' } });
    } catch (e) { return new Response('Fetch failed: ' + e.message, { status: 502, headers: cors }); }
  }
}