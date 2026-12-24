import react from "@vitejs/plugin-react";
import { fileURLToPath } from "node:url";
import { defineConfig, loadEnv } from "vite";

const envDir = fileURLToPath(new URL("./", import.meta.url));

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, envDir, "");

  if (!env.BASE_API) {
    throw new Error("BASE_API must be set in the project-root .env file.");
  }

  const proxy = {
    "/api": {
      target: env.BASE_API,
      changeOrigin: true,
    },
    "/location-api": {
      target: "https://qs-inidanpost.vercel.app",
      changeOrigin: true,
      rewrite: (path) => path.replace(/^\/location-api/, ""),
    },
  };

  return {
    plugins: [react()],
    envDir,
    envPrefix: ["VITE_", "BASE_"],
    server: {
      port: 5173,
      proxy,
    },
    preview: { proxy },
  };
});
