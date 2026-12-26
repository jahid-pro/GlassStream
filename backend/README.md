# GlassStream Remote Provider API

Deploy this directory on any VPS, Render, Railway, Fly.io, or local machine so any GlassStream Android device can fetch normalized streams remotely.

## Setup
1. Copy `.env.example` to `.env` and configure `REMOTE_API_AUTH`.
2. Place your `.js` provider modules (e.g., `4khdhub.js`, `hdplay4u.js`, `moviebox.js`, `topcartoons.js`, etc.) inside `backend/providers/`.
3. Install dependencies and start the server:
   ```bash
   npm install
   npm start
   ```
4. In the GlassStream Android app, open **Profile -> Settings -> Remote Provider API** and enter your server URL (e.g. `http://10.0.2.2:4000` for Android Emulator or `https://your-host.example.com`) and your `REMOTE_API_AUTH` token.
