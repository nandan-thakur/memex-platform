// Types for modules the shell loads from remotes at runtime.
declare module 'docs/App' {
  import type { ComponentType } from 'react';
  const DocsApp: ComponentType;
  export default DocsApp;
}
declare module 'admin/App' {
  import type { ComponentType } from 'react';
  const AdminApp: ComponentType;
  export default AdminApp;
}
