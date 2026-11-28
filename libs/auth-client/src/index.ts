/**
 * Shared session client. The shell and every remote (docs, admin) import this
 * package; Module Federation shares it as a singleton, so they all see the same
 * in-memory access token and the same React auth context.
 */
export * from './api';
export * from './auth';
