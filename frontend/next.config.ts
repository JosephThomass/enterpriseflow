import type { NextConfig } from "next";

// Static export: the build produces plain HTML/JS in out/, served by nginx locally
// and by Firebase Hosting in production (docs/01-requirements.md D14).
const nextConfig: NextConfig = {
  output: "export",
  trailingSlash: true,
};

export default nextConfig;
