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
  ".ico": "image/x-icon",
  ".webmanifest": "application/manifest+json"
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

async function callGemini(prompt, jsonMode = true) {
  const apiKey = process.env.GEMINI_API_KEY;
  if (!apiKey) throw new Error("Missing GEMINI_API_KEY secret");
  const res = await fetch(
    `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${apiKey}`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        contents: [{ parts: [{ text: prompt }] }],
        generationConfig: jsonMode ? { responseMimeType: "application/json" } : {}
      })
    }
  );
  const data = await res.json();
  if (!res.ok) throw new Error(data?.error?.message || `Gemini error ${res.status}`);
  return data?.candidates?.[0]?.content?.parts?.[0]?.text || "{}";
}

const server = http.createServer((req, res) => {
  const urlPath = (req.url || "/").split("?")[0];

  if (urlPath === "/healthz" || urlPath === "/_ah/health") {
    res.writeHead(200, { "Content-Type": "application/json; charset=utf-8" });
    res.end(JSON.stringify({ ok: true, service: "DocuSimilarity AI App" }));
    return;
  }

  // 1) 51-Module Similarity Audit API
  if (req.method === "POST" && urlPath === "/api/compare") {
    let body = "";
    req.on("data", chunk => {
      body += chunk;
      if (body.length > 6 * 1024 * 1024) req.destroy();
    });
    req.on("end", async () => {
      try {
        const { masterText = "", candidateText = "", localMetrics = {} } = JSON.parse(body || "{}");
        const prompt = `You are DocuSimilarity AI. Perform a deep academic integrity and document similarity audit across 51 specialized modules (Jaccard, Cosine, N-gram, Semantic, Structural, Citation, Formatting).
Local computed metrics: ${JSON.stringify(localMetrics)}
Return ONLY valid JSON:
{
  "similarityScore": number (0-100),
  "verdict": "Low"|"Moderate"|"High",
  "moduleBreakdown": [{"module":"...","score":number,"status":"Pass"|"Review"|"High Match"}],
  "matchedPassages": [{"candidateText":"...","masterText":"...","similarity":number,"module":"..."}],
  "recommendations": ["..."],
  "summary": "..."
}
MASTER:
${masterText.slice(0, 15000)}
CANDIDATE:
${candidateText.slice(0, 15000)}`;
        const text = await callGemini(prompt, true);
        res.writeHead(200, { "Content-Type": "application/json; charset=utf-8" });
        res.end(text);
      } catch (err) {
        res.writeHead(500, { "Content-Type": "application/json" });
        res.end(JSON.stringify({ error: err.message }));
      }
    });
    return;
  }

  // 2) Student AI Toolkit & Regional Document Generator API
  if (req.method === "POST" && urlPath === "/api/generate") {
    let body = "";
    req.on("data", chunk => { body += chunk; });
    req.on("end", async () => {
      try {
        const { topic = "", docType = "Project Report", region = "India University", pages = 10, notes = "" } = JSON.parse(body || "{}");
        const prompt = `Generate a structured academic ${docType} for region/university format: ${region}. Target length approx ${pages} pages.
Include: Title Page, Declaration, Certificate, Abstract, Table of Contents, Chapters, Diagrams/Charts descriptions, References.
Topic: ${topic}
Extra Notes: ${notes}
Return ONLY valid JSON:
{"title":"...","meta":{"region":"...","docType":"...","pages":${pages}},"toc":["..."],"sections":[{"heading":"...","content":"..."}],"charts":[{"title":"...","type":"bar","labels":["A","B","C"],"values":[10,25,15]}],"references":["..."]}`;
        const text = await callGemini(prompt, true);
        res.writeHead(200, { "Content-Type": "application/json; charset=utf-8" });
        res.end(text);
      } catch (err) {
        res.writeHead(500, { "Content-Type": "application/json" });
        res.end(JSON.stringify({ error: err.message }));
      }
    });
    return;
  }

  // Static files
  const filePath = resolveFilePath(urlPath);
  if (!filePath) {
    res.writeHead(404, { "Content-Type": "text/plain; charset=utf-8" });
    res.end("Not Found");
    return;
  }
  const ext = path.extname(filePath).toLowerCase();
  res.writeHead(200, { "Content-Type": MIME_TYPES[ext] || "application/octet-stream" });
  fs.createReadStream(filePath).pipe(res);
});

server.listen(PORT, "0.0.0.0", () => console.log(`DocuSimilarity AI Web App on port ${PORT}`));