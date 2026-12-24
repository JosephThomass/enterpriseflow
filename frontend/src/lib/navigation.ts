// The 18 pages from the brief. `built: false` pages are shown as planned, not as links,
// so the UI never shows a button that does nothing. Flip to true as you build each one.
export type NavItem = { label: string; href: string; built: boolean };

export const NAV_SECTIONS: { title: string; items: NavItem[] }[] = [
  {
    title: "Overview",
    items: [
      { label: "Dashboard", href: "/", built: true },
      { label: "System health", href: "/health", built: false },
    ],
  },
  {
    title: "Invoices",
    items: [
      { label: "Invoices", href: "/invoices", built: false },
      { label: "Submit invoice", href: "/invoices/new", built: false },
      { label: "Bulk upload", href: "/invoices/bulk", built: false },
    ],
  },
  {
    title: "Processing",
    items: [
      { label: "Transactions", href: "/transactions", built: false },
      { label: "Failed", href: "/failed", built: false },
      { label: "Retries", href: "/retries", built: false },
      { label: "Dead-letter queue", href: "/dead-letter", built: false },
    ],
  },
  {
    title: "Configuration",
    items: [
      { label: "Workflows", href: "/workflows", built: false },
      { label: "Clients", href: "/clients", built: false },
      { label: "API keys", href: "/api-keys", built: false },
    ],
  },
  {
    title: "Administration",
    items: [
      { label: "Users & roles", href: "/users", built: false },
      { label: "Audit log", href: "/audit", built: false },
      { label: "Reports", href: "/reports", built: false },
    ],
  },
];
