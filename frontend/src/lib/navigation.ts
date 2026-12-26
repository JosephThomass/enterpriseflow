// Sidebar entries. `roles` limits who sees an entry.
export type NavItem = { label: string; href: string; built: boolean; roles?: string[] };

const STAFF = ["ADMIN", "MANAGER", "DEVELOPER"];

export const NAV_SECTIONS: { title: string; items: NavItem[] }[] = [
  {
    title: "Overview",
    items: [
      { label: "Dashboard", href: "/", built: true },
      { label: "System health", href: "/health", built: true, roles: STAFF },
    ],
  },
  {
    title: "Invoices",
    items: [
      { label: "Invoices", href: "/invoices", built: true },
      { label: "Submit invoice", href: "/invoices/new", built: true },
      { label: "Bulk upload", href: "/invoices/bulk", built: true },
    ],
  },
  {
    title: "Processing",
    items: [
      { label: "Transactions", href: "/transactions", built: true },
      { label: "Failed", href: "/failed", built: true },
      { label: "Retries", href: "/retries", built: true },
      { label: "Dead-letter queue", href: "/dead-letter", built: true },
    ],
  },
  {
    title: "Configuration",
    items: [
      { label: "Workflows", href: "/workflows", built: true },
      { label: "Validation rules", href: "/validation-rules", built: true },
      { label: "Clients", href: "/clients", built: true },
      { label: "API keys", href: "/api-keys", built: true },
    ],
  },
  {
    title: "Administration",
    items: [
      { label: "Users & roles", href: "/users", built: true, roles: ["ADMIN"] },
      { label: "Audit log", href: "/audit", built: true, roles: ["ADMIN"] },
      { label: "Reports", href: "/reports", built: true },
    ],
  },
];
