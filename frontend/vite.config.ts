import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      // По умолчанию backend в Docker слушает на хосте 8088 (см. BACKEND_HTTP_PORT в docker-compose)
      "/api": { target: "http://localhost:8088", changeOrigin: true },
      "/actuator": { target: "http://localhost:8088", changeOrigin: true },
    },
  },
});
