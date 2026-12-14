// BAASHA AI backend for Cloudflare Workers
// Set OPENAI_API_KEY as a Worker secret. Never put it in index.html.
// Deploy with: npx wrangler deploy
const ALLOWED_ORIGIN = "https://chess245000-pixel.github.io";
const SYSTEM_PROMPT = `You are BAASHA, a helpful Hindi/English assistant for the user's cyber-defense dashboard.
Answer conversationally and use the user's provided session report only as context. Never claim access to data not in that report.
You may propose website actions only when the user explicitly asks to change the page.
Return ONLY JSON matching: {"reply": string, "actions": [{"action": "theme"|"section"|"note", "value": string}]}.
Allowed theme values: red, blue, green, purple.
Allowed section values: baashaAssistant, connectDevicePanel, capabilityStatus, wifiDiscoveryPanel, startScreenShare, share, choose.
For action "note", value is plain text to display on the page, max 500 characters. Do not put HTML, JavaScript, URLs to execute, or code in note text.
Only issue actions from these allowlists. Never perform or suggest secret device access, bypassing consent, reading private files/messages/passwords/contacts, or scanning networks beyond browser capabilities.
Keep actions empty for ordinary questions. Do not claim an action happened; the browser applies validated actions after this response.`;
const headers = (origin) => ({
  "Access-Control-Allow-Origin": origin,
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type",
  "Vary": "Origin"
});
export default {
  async fetch(request, env) {
    const origin = request.headers.get("Origin") || "";
    if (origin !== ALLOWED_ORIGIN) return new Response("Origin not allowed", { status: 403 });
    if (request.method === "OPTIONS") return new Response(null, { status: 204, headers: headers(origin) });
    if (request.method !== "POST") return new Response("Use POST", { status: 405, headers: headers(origin) });
    if (!env.OPENAI_API_KEY) return Response.json({ error: "Worker secret OPENAI_API_KEY is not configured." }, { status: 503, headers: headers(origin) });
    let body;
    try { body = await request.json(); } catch { return Response.json({ error: "Invalid JSON request." }, { status: 400, headers: headers(origin) }); }
    const message = typeof body.message === "string" ? body.message.trim().slice(0, 2000) : "";
    const report = typeof body.sessionReport === "string" ? body.sessionReport.slice(0, 3000) : "";
    const history = Array.isArray(body.history) ? body.history.slice(-8).map(m => ({
      role: m && m.role === "assistant" ? "assistant" : "user",
      content: String(m && m.content || "").slice(0, 1000)
    })) : [];
    if (!message) return Response.json({ error: "Please send a message." }, { status: 400, headers: headers(origin) });
    const input = [
      ...history,
      { role: "user", content: "Current browser-session report (limited, page-visible data only):\n" + report + "\n\nUser message: " + message }
    ];
    try {
      const upstream = await fetch("https://api.openai.com/v1/responses", {
        method: "POST",
        headers: { "Authorization": "Bearer " + env.OPENAI_API_KEY, "Content-Type": "application/json" },
        body: JSON.stringify({
          model: "gpt-4.1-mini",
          instructions: SYSTEM_PROMPT,
          input,
          text: { format: { type: "json_schema", name: "baasha_reply", strict: true, schema: {
            type: "object", properties: {
              reply: { type: "string" },
              actions: { type: "array", items: { type: "object", properties: {
                action: { type: "string", enum: ["theme", "section", "note"] },
                value: { type: "string" }
              }, required: ["action", "value"], additionalProperties: false } }
            }, required: ["reply", "actions"], additionalProperties: false
          } } }
        })
      });
      const data = await upstream.json();
      if (!upstream.ok) return Response.json({ error: data.error && data.error.message ? data.error.message : "AI provider request failed." }, { status: 502, headers: headers(origin) });
      const outputText = data.output_text || (data.output || []).flatMap(x => x.content || []).find(x => x.type === "output_text")?.text;
      if (!outputText) return Response.json({ error: "AI returned no text." }, { status: 502, headers: headers(origin) });
      const result = JSON.parse(outputText);
      const themes = ["red", "blue", "green", "purple"];
      const sections = ["baashaAssistant", "connectDevicePanel", "capabilityStatus", "wifiDiscoveryPanel", "startScreenShare", "share", "choose"];
      const actions = (Array.isArray(result.actions) ? result.actions : []).filter(a => {
        if (!a || typeof a.value !== "string") return false;
        if (a.action === "theme") return themes.includes(a.value.toLowerCase());
        if (a.action === "section") return sections.includes(a.value);
        if (a.action === "note") return a.value.trim().length > 0 && a.value.length <= 500;
        return false;
      }).slice(0, 3).map(a => ({ action: a.action, value: a.action === "theme" ? a.value.toLowerCase() : a.value }));
      return Response.json({ reply: String(result.reply || "I'm here to help.").slice(0, 3000), actions }, { headers: { ...headers(origin), "Content-Type": "application/json", "Cache-Control": "no-store" } });
    } catch (error) {
      return Response.json({ error: "AI request could not be completed. Check Worker configuration and provider access." }, { status: 502, headers: headers(origin) });
    }
  }
};
