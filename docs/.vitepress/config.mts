import { defineConfig } from 'vitepress';

export default defineConfig({
  title: 'Memex',
  description: 'Documentation for the Memex platform: micro-frontends, Spring Boot services and the AI service.',
  base: '/memex-platform/',
  cleanUrls: true,
  lastUpdated: false,
  ignoreDeadLinks: [/^https?:\/\/localhost/],
  appearance: true,
  head: [['link', { rel: 'icon', type: 'image/svg+xml', href: '/memex-platform/logo.svg' }]],
  themeConfig: {
    logo: '/logo.svg',
    siteTitle: 'Memex',
    nav: [
      { text: 'Guide', link: '/getting-started' },
      { text: 'Architecture', link: '/architecture' },
      { text: 'API', link: '/api' },
    ],
    sidebar: [
      {
        text: 'Introduction',
        items: [
          { text: 'Overview', link: '/overview' },
          { text: 'Architecture', link: '/architecture' },
          { text: 'Screenshots', link: '/screenshots' },
        ],
      },
      {
        text: 'Run it',
        items: [
          { text: 'Getting started', link: '/getting-started' },
          { text: 'Running with Docker', link: '/docker' },
          { text: 'Configuration', link: '/configuration' },
        ],
      },
      {
        text: 'Modules',
        items: [
          { text: 'Micro-frontends', link: '/frontend' },
          { text: 'Backend services', link: '/services' },
          { text: 'AI service', link: '/ai-service' },
          { text: 'Admin panel', link: '/admin-panel' },
        ],
      },
      {
        text: 'Reference',
        items: [
          { text: 'API reference', link: '/api' },
          { text: 'Tech stack and decisions', link: '/tech-decisions' },
          { text: 'Testing', link: '/testing' },
          { text: 'Troubleshooting', link: '/troubleshooting' },
        ],
      },
    ],
    socialLinks: [{ icon: 'github', link: 'https://github.com/nandan-thakur/memex-platform' }],
    search: { provider: 'local' },
    outline: { level: [2, 3], label: 'On this page' },
    editLink: {
      pattern: 'https://github.com/nandan-thakur/memex-platform/edit/main/docs/:path',
      text: 'Edit this page on GitHub',
    },
    footer: { message: 'Memex platform documentation', copyright: 'MIT License' },
  },
});
