/// <reference types='vitest' />
import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';
import { federation } from '@module-federation/vite';
import { nxReadySignal } from '@nx/vite/plugins/nx-ready-signal.plugin';

/** Docs = Module Federation remote. Exposes DocsApp (catalogue, editor, search) to the shell. */
export default defineConfig({
  root: import.meta.dirname,
  cacheDir: '../../node_modules/.vite/apps/docs',
  server: { port: 4201, host: 'localhost', cors: true, origin: 'http://localhost:4201' },
  preview: { port: 4301, host: 'localhost', cors: true },
  plugins: [
    react(),
    federation({
      name: 'docs',
      filename: 'remoteEntry.js',
      exposes: { './App': './src/app/app.tsx' },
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
    name: '@memex/docs',
    watch: false,
    globals: true,
    environment: 'jsdom',
    setupFiles: ['./src/test-setup.ts'],
    include: ['{src,tests}/**/*.{test,spec}.{js,mjs,cjs,ts,mts,cts,jsx,tsx}'],
    reporters: ['default'],
  },
});
