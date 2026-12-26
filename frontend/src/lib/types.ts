export type TxStatus = "PENDING" | "PROCESSING" | "SUCCESSFUL" | "FAILED" | "RETRY_SCHEDULED" | "DEAD_LETTER";

export type TxSummary = {
  id: string;
  correlationId: string;
  clientId: string;
  clientCode: string | null;
  invoiceNumber: string;
  status: TxStatus;
  submittedAt: string;
  processedAt: string | null;
  processingDurationMs: number | null;
  retryCount: number;
  failureCode: string | null;
  failureReason: string | null;
};

export type Client = {
  id: string;
  name: string;
  code: string;
  contactEmail: string | null;
  status: "ACTIVE" | "SUSPENDED" | "DELETED";
  permissions: string[];
  maxInvoiceAmount: number | null;
  dailyTransactionLimit: number | null;
  rateLimitPerMinute: number;
  defaultWorkflowId: string | null;
  createdAt: string;
  version: number;
};

export type RuleDefinition = { type: string; params: Record<string, unknown> };

export type Workflow = {
  id: string;
  name: string;
  description: string | null;
  active: boolean;
  isDefault: boolean;
  currentVersion: number;
  definition: { rules: RuleDefinition[]; disabledValidationRules: string[] };
  changeNote: string | null;
  updatedAt: string;
  version: number;
};

export type SubmissionAccepted = {
  transactionId: string;
  invoiceId: string;
  invoiceNumber: string;
  correlationId: string;
  status: string;
};

export type BatchResult = {
  correlationId: string;
  received: number;
  accepted: { row: number; result: SubmissionAccepted }[];
  rejected: { row: number; invoiceNumber: string | null; code: string; errors: { field: string | null; message: string }[] }[];
};
