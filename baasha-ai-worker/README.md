# BAASHA AI Worker setup

This is the private-key-safe backend for the static BAASHA GitHub Pages website.

## Deploy using Cloudflare Workers

1. Create/sign in to a Cloudflare account and install Node.js.
2. In a terminal, clone this repository, then run:
   `cd baasha-ai-worker`
   `npx wrangler login`
   `npx wrangler secret put OPENAI_API_KEY`
   Paste your own OpenAI API key into the secure prompt. Do not commit it to GitHub.
3. Deploy:
   `npx wrangler deploy`
4. Copy the deployed Worker base URL (for example, `https://baasha-ai.<your-subdomain>.workers.dev`).
5. Open https://chess245000-pixel.github.io/PROTECTINGVIRUS/ and paste that base URL into “Secure AI Worker URL”, then press “Save AI endpoint”.

The Worker only accepts requests from the published GitHub Pages origin and validates every returned page action. Supported live changes are theme colors, navigation to approved page sections, and plain-text notes. It does not execute AI-generated JavaScript/HTML and does not edit/push repository source code.

## Notes
- An AI provider account and API usage may incur charges.
- GitHub Pages alone cannot keep an API key secret; the key belongs in the Worker secret.
- Test from the deployed GitHub Pages website over HTTPS. Do not claim live AI is connected until the Worker has been deployed and the endpoint has been saved and tested.
