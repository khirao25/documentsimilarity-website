const http = require("node:http");
const fs = require("node:fs");
const path = require("node:path");

const PORT = Number(process.env.PORT) || 8080;
const PUBLIC_DIR = path.join(__dirname, "public");

const MIME_TYPES = {
  ".html": "text/html; charset=utf-8",
  ".json": "application/json; charset=utf-8",
  ".txt": "text/plain; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".js": "application/javascript; charset=utf-8",
  ".png": "image/png",
  ".svg": "image/svg+xml",
  ".ico": "image/x-icon"
};

function resolveFilePath(urlPath) {
  const cleanPath = decodeURIComponent((urlPath || "/").split("?")[0]).replace(/\/+$/, "") || "/";
  const candidates = [];

  if (cleanPath === "/") {
    candidates.push(path.join(PUBLIC_DIR, "index.html"));
  } else {
    const rel = cleanPath.replace(/^\/+/, "");
    candidates.push(path.join(PUBLIC_DIR, rel));
    candidates.push(path.join(PUBLIC_DIR, rel, "index.html"));
    candidates.push(path.join(PUBLIC_DIR, `${rel}.html`));
  }

  for (const candidate of candidates) {
    const resolved = path.resolve(candidate);
    if (!resolved.startsWith(PUBLIC_DIR)) return null;
    if (fs.existsSync(resolved) && fs.statSync(resolved).isFile()) return resolved;
  }
  return null;
}

const server = http.createServer((req, res) => {
  const urlPath = (req.url || "/").split("?")[0];

  if (urlPath === "/healthz" || urlPath === "/_ah/health") {
    res.writeHead(200, { "Content-Type": "application/json; charset=utf-8" });
    res.end(JSON.stringify({ ok: true, service: "DocuSimilarity AI web" }));
    return;
  }

  if (req.method === "POST" && urlPath === "/api/compare") {
    let body = "";
    req.on("data", chunk => {
      body += chunk;
      if (body.length > 5 * 1024 * 1024) req.destroy();
    });
    req.on("end", async () => {
      try {
        const { masterText = "", candidateText = "" } = JSON.parse(body || "{}");
        if (!process.env.GEMINI_API_KEY) {
          res.writeHead(500, { "Content-Type": "application/json" });
          return res.end(JSON.stringify({ error: "Missing GEMINI_API_KEY" }));
        }

        const prompt = `Compare MASTER and CANDIDATE for similarity and plagiarism.
Return ONLY valid JSON:
{"similarityScore": number (0-100), "verdict": "Low"|"Moderate"|"High", "matchedPassages": [{"candidateText":"...","masterText":"...","similarity":number}], "summary":"..."}

MASTER:
${masterText.slice(0, 15000)}

CANDIDATE:
${candidateText.slice(0, 15000)}`;

        const geminiRes = await fetch(
          `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${process.env.GEMINI_API_KEY}`,
          {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
              contents: [{ parts: [{ text: prompt }] }],
              generationConfig: { responseMimeType: "application/json" }
            })
          }
        );

        const data = await geminiRes.json();
        const text = data?.candidates?.[0]?.content?.parts?.[0]?.text || "{}";
        res.writeHead(200, { "Content-Type": "application/json; charset=utf-8" });
        res.end(text);
      } catch (err) {
        res.writeHead(500, { "Content-Type": "application/json" });
        res.end(JSON.stringify({ error: err.message }));
      }
    });
    return;
  }

  const filePath = resolveFilePath(urlPath);
  if (!filePath) {
    res.writeHead(404, { "Content-Type": "text/plain; charset=utf-8" });
    res.end("Not Found");
    return;
  }

  const ext = path.extname(filePath).toLowerCase();
  const contentType = MIME_TYPES[ext] || "application/octet-stream";
  res.writeHead(200, { "Content-Type": contentType });
  fs.createReadStream(filePath).pipe(res);
});

server.listen(PORT, "0.0.0.0", () => {
  console.log(`DocuSimilarity server running on port ${PORT}`);
});