/// <reference types='vitest' />
import { loadEnv } from 'vite';
import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';
import { federation } from '@module-federation/vite';
import { nxReadySignal } from '@nx/vite/plugins/nx-ready-signal.plugin';

/**
 * Shell = Module Federation host. It owns chrome, theme, auth and routing, and
 * loads the docs and admin remotes at runtime from their remoteEntry.js.
 * Remote URLs are build-time env so deployments can point at any origin.
 */
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, import.meta.dirname, '');
  const docsEntry = env.VITE_MEMEX_DOCS_REMOTE ?? 'http://localhost:4201/remoteEntry.js';
  const adminEntry = env.VITE_MEMEX_ADMIN_REMOTE ?? 'http://localhost:4202/remoteEntry.js';
  return {
    root: import.meta.dirname,
    cacheDir: '../../node_modules/.vite/apps/shell',
    server: { port: 4200, host: 'localhost' },
    preview: { port: 4300, host: 'localhost' },
    plugins: [
      react(),
      federation({
        name: 'shell',
        remotes: {
          docs: { type: 'module', name: 'docs', entry: docsEntry },
          admin: { type: 'module', name: 'admin', entry: adminEntry },
        },
        shared: {
          react: { singleton: true, requiredVersion: '^19.0.0' },
          'react-dom': { singleton: true, requiredVersion: '^19.0.0' },
          'react-router-dom': { singleton: true, requiredVersion: '^7.18.7' },
          '@memex/auth-client': { singleton: true },
        },
        dts: false,
      }),
      nxReadySignal(),
    ],
    build: {
      outDir: './dist',
      emptyOutDir: true,
      target: 'esnext',
      reportCompressedSize: true,
      commonjsOptions: { transformMixedEsModules: true },
    },
    test: {
      name: '@memex/shell',
      watch: false,
      globals: true,
      environment: 'jsdom',
      setupFiles: ['./src/test-setup.ts'],
      include: ['{src,tests}/**/*.{test,spec}.{js,mjs,cjs,ts,mts,cts,jsx,tsx}'],
      reporters: ['default'],
    },
  };
});
