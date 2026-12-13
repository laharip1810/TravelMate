# TravelMate web app (React + Vite)

```powershell
npm install
npm run dev       # http://localhost:5173, proxies /api to http://localhost:8080 (VITE_BACKEND_URL)
npm test          # Vitest
npm run build     # production build in dist/
```

Production builds call the API at `VITE_API_BASE_URL` (set at **build time**, e.g.
`https://travelmate-api.onrender.com`, without `/api`). Every `VITE_` variable is public - never put secrets here;
the Gemini key lives only on the backend.

Structure: `src/api` (Axios client), `src/context`, `src/components` (layout, cards, maps, media, ui),
`src/pages/public | app | admin`, `src/styles` (design tokens and CSS), `src/test`.
