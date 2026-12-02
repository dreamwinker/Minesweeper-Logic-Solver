import { defineConfig } from 'vite';

// GitHub Pages serves this project from a repository subpath.
// Keep relative paths for local preview and Capacitor Android builds.
export default defineConfig({
  base: process.env.VITE_BASE_PATH || './'
});
