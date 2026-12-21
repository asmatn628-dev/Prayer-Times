export interface Env {
  VERSION_BUCKET: R2Bucket;
  ADMIN_TOKEN?: string;
  R2_READ_TOKEN?: string;
}

const OBJECT_KEY = "version.json";

const CORS_HEADERS: Record<string, string> = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, PUT, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization, X-Read-Token",
};

function jsonResponse(body: string, status = 200, cacheControl = "no-store"): Response {
  return new Response(body, {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": status === 200 ? cacheControl : "no-store",
      ...CORS_HEADERS,
    },
  });
}

function timingSafeEquals(a: string, b: string): boolean {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}

function isAuthorized(request: Request, env: Env): boolean {
  const token = env.ADMIN_TOKEN?.trim();
  if (!token) {
    return false;
  }
  const authHeader = request.headers.get("Authorization") ?? "";
  return timingSafeEquals(authHeader, `Bearer ${token}`);
}

function isReadAuthorized(request: Request, env: Env): boolean {
  const readToken = env.R2_READ_TOKEN?.trim();
  if (!readToken) {
    // No R2_READ_TOKEN secret configured -> public read fallback
    return true;
  }
  const headerToken = request.headers.get("X-Read-Token")?.trim() ?? "";
  const authHeader = request.headers.get("Authorization")?.trim() ?? "";
  const bearerToken = authHeader.startsWith("Bearer ") ? authHeader.slice(7).trim() : "";
  return (
    (headerToken.length > 0 && timingSafeEquals(headerToken, readToken)) ||
    (bearerToken.length > 0 && timingSafeEquals(bearerToken, readToken))
  );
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
      if (!isReadAuthorized(request, env)) {
        return jsonResponse(JSON.stringify({ error: "Unauthorized" }), 401);
      }
      try {
        const object = await env.VERSION_BUCKET.get(OBJECT_KEY);
        if (!object) {
          return jsonResponse(
            JSON.stringify({ error: "version.json not found in R2 bucket" }),
            404,
          );
        }
        const text = await object.text();
        const cacheHeader = env.R2_READ_TOKEN?.trim()
          ? "private, no-store"
          : "public, max-age=60";
        return jsonResponse(text, 200, cacheHeader);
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
