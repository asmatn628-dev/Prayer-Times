export interface Env {
  VERSION_BUCKET: R2Bucket;
  ADMIN_TOKEN?: string;
}

const OBJECT_KEY = "version.json";

const CORS_HEADERS: Record<string, string> = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, PUT, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization",
};

function jsonResponse(body: string, status = 200, cacheSeconds = 60): Response {
  return new Response(body, {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": status === 200 ? `public, max-age=${cacheSeconds}` : "no-store",
      ...CORS_HEADERS,
    },
  });
}

function isAuthorized(request: Request, env: Env): boolean {
  if (!env.ADMIN_TOKEN || env.ADMIN_TOKEN.trim().length === 0) {
    return false;
  }
  const authHeader = request.headers.get("Authorization") ?? "";
  return authHeader === `Bearer ${env.ADMIN_TOKEN}`;
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }

    const url = new URL(request.url);
    const path = url.pathname;

    if (path !== "/" && path !== "/version.json") {
      return jsonResponse(JSON.stringify({ error: "Not found" }), 404);
    }

    if (request.method === "GET") {
      try {
        const object = await env.VERSION_BUCKET.get(OBJECT_KEY);
        if (!object) {
          return jsonResponse(
            JSON.stringify({ error: "version.json not found in R2 bucket" }),
            404,
          );
        }
        const text = await object.text();
        return jsonResponse(text, 200, 60);
      } catch (err) {
        console.error("Failed to read version.json from R2", err);
        return jsonResponse(JSON.stringify({ error: "Failed to read config" }), 500);
      }
    }

    if (request.method === "PUT") {
      if (!isAuthorized(request, env)) {
        return jsonResponse(JSON.stringify({ error: "Unauthorized" }), 401);
      }
      try {
        const rawBody = await request.text();
        const parsed = JSON.parse(rawBody) as Record<string, unknown>;
        if (typeof parsed.version !== "string" || typeof parsed.build !== "number") {
          return jsonResponse(
            JSON.stringify({ error: "Body must include string 'version' and numeric 'build'" }),
            400,
          );
        }
        await env.VERSION_BUCKET.put(OBJECT_KEY, JSON.stringify(parsed, null, 2), {
          httpMetadata: { contentType: "application/json; charset=utf-8" },
        });
        return jsonResponse(JSON.stringify({ ok: true, key: OBJECT_KEY }), 200);
      } catch {
        return jsonResponse(JSON.stringify({ error: "Invalid JSON payload" }), 400);
      }
    }

    return jsonResponse(JSON.stringify({ error: "Method not allowed" }), 405);
  },
};
