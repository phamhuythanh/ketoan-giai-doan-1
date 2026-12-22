export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (!url.pathname.startsWith("/api/")) {
      return env.ASSETS.fetch(request);
    }
    if (!env.BACKEND_ORIGIN) {
      return new Response("Chưa cấu hình BACKEND_ORIGIN", { status: 500 });
    }
    const target = new URL(url.pathname + url.search, env.BACKEND_ORIGIN);
    const headers = new Headers(request.headers);
    const ip = request.headers.get("CF-Connecting-IP");
    if (ip) headers.set("X-Forwarded-For", ip);
    headers.set("X-Forwarded-Proto", "https");
    let upstream;
    try {
      upstream = await fetch(target, {
        method: request.method,
        headers,
        body: ["GET", "HEAD"].includes(request.method) ? undefined : request.body,
        redirect: "manual",
      });
    } catch {
      return new Response(
        JSON.stringify({ code: "KHONG_KET_NOI_DUOC", message: "Không kết nối được máy chủ. Hãy kiểm tra máy chủ và Tunnel." }),
        { status: 502, headers: { "Content-Type": "application/json; charset=utf-8" } }
      );
    }
    const res = new Response(upstream.body, upstream);
    res.headers.set("Cache-Control", "no-store");
    res.headers.set("X-Content-Type-Options", "nosniff");
    return res;
  },
};
