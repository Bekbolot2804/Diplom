const API = "";

export function getToken(): string | null {
  return localStorage.getItem("token");
}

export function setToken(t: string | null) {
  if (t) localStorage.setItem("token", t);
  else localStorage.removeItem("token");
}

async function authHeaders(): Promise<HeadersInit> {
  const t = getToken();
  const h: Record<string, string> = { "Content-Type": "application/json" };
  if (t) h.Authorization = `Bearer ${t}`;
  return h;
}

export async function login(email: string, password: string) {
  const r = await fetch(`${API}/api/auth/login`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ email, password }),
  });
  if (!r.ok) throw new Error("bad");
  const j = await r.json();
  return j.token as string;
}

export async function register(email: string, password: string) {
  const r = await fetch(`${API}/api/auth/register`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ email, password }),
  });
  if (!r.ok) throw new Error("bad");
  const j = await r.json();
  return j.token as string;
}

export type Me = {
  email: string;
  role: string;
  accountId: number;
  balance: number;
  currency: string;
  fraudFrozen: boolean;
};

export async function me(): Promise<Me> {
  const r = await fetch(`${API}/api/auth/me`, { headers: await authHeaders() });
  if (!r.ok) throw new Error("unauthorized");
  return r.json();
}

export type Tx = {
  id: number;
  amount: string;
  txType?: string;
  counterpartyEmail?: string | null;
  merchant: string;
  status: string;
  bankStatus: string | null;
  mlFraudScore: number | null;
  mlIsFraud: boolean | null;
  sparkFraudScore: number | null;
  sparkIsFraud: boolean | null;
  createdAt: string;
};

export type TransferRecipient = {
  userId: number;
  email: string;
};

export type DemoProfile = "LEGIT" | "FRAUD";

export async function listTransactions(): Promise<Tx[]> {
  const r = await fetch(`${API}/api/transactions`, { headers: await authHeaders() });
  if (!r.ok) throw new Error("failed");
  return r.json();
}

export type ApiError = { error: string; message?: string };

export async function parseApiError(r: Response): Promise<string> {
  try {
    const j = (await r.json()) as ApiError;
    return j.message || j.error || `Ошибка ${r.status}`;
  } catch {
    return `Ошибка ${r.status}`;
  }
}

export async function createTransaction(
  amount: number,
  merchant: string,
  demoProfile?: DemoProfile
) {
  const body: Record<string, unknown> = { amount, merchant };
  if (demoProfile === "FRAUD") {
    body.demoProfile = "FRAUD";
  }
  const r = await fetch(`${API}/api/transactions`, {
    method: "POST",
    headers: await authHeaders(),
    body: JSON.stringify(body),
  });
  if (!r.ok) {
    const msg = await parseApiError(r);
    throw new Error(msg);
  }
  return r.json() as Promise<Tx>;
}

export async function listTransferRecipients(): Promise<TransferRecipient[]> {
  const r = await fetch(`${API}/api/transfers/recipients`, { headers: await authHeaders() });
  if (!r.ok) throw new Error("failed");
  return r.json();
}

export async function createTransfer(
  recipientUserId: number,
  amount: number,
  demoProfile?: DemoProfile
) {
  const body: Record<string, unknown> = { recipientUserId, amount };
  if (demoProfile === "FRAUD") {
    body.demoProfile = "FRAUD";
  }
  const r = await fetch(`${API}/api/transfers`, {
    method: "POST",
    headers: await authHeaders(),
    body: JSON.stringify(body),
  });
  if (!r.ok) {
    const msg = await parseApiError(r);
    throw new Error(msg);
  }
  return r.json() as Promise<Tx>;
}

export type Benchmark = {
  id: number;
  name: string;
  transactionCount: number;
  durationMs: number | null;
  throughputTps: number | null;
  mlAvgLatencyMs: number | null;
  mlP95LatencyMs: number | null;
  sparkNote: string | null;
  createdAt: string;
};

export type AdminUser = {
  id: number;
  email: string;
  role: string;
  balance: number;
  currency: string;
  fraudFrozen: boolean;
  fraudFrozenAt: string | null;
  fraudFrozenReason: string | null;
  fraudFrozenTxId: number | null;
};

export async function listBenchmarks(): Promise<Benchmark[]> {
  const r = await fetch(`${API}/api/admin/benchmarks`, { headers: await authHeaders() });
  if (!r.ok) throw new Error("failed");
  return r.json();
}

export async function runBenchmark(count: number, fraudRatio: number, name: string) {
  const r = await fetch(`${API}/api/admin/benchmarks/run`, {
    method: "POST",
    headers: await authHeaders(),
    body: JSON.stringify({ count, fraudRatio, name }),
  });
  if (!r.ok) throw new Error("failed");
  return r.json() as Promise<Benchmark>;
}

export async function listAdminUsers(): Promise<AdminUser[]> {
  const r = await fetch(`${API}/api/admin/users`, { headers: await authHeaders() });
  if (!r.ok) throw new Error("failed");
  return r.json();
}

export async function unfreezeUser(userId: number): Promise<AdminUser> {
  const r = await fetch(`${API}/api/admin/users/${userId}/unfreeze`, {
    method: "POST",
    headers: await authHeaders(),
  });
  if (!r.ok) throw new Error("failed");
  return r.json();
}

export async function updateAdminUserBalance(
  userId: number,
  balance: number
): Promise<AdminUser> {
  const r = await fetch(`${API}/api/admin/users/${userId}/balance`, {
    method: "POST",
    headers: await authHeaders(),
    body: JSON.stringify({ balance }),
  });
  if (!r.ok) {
    const msg = await parseApiError(r);
    throw new Error(msg);
  }
  return r.json();
}

export async function deleteAdminUser(userId: number): Promise<void> {
  const r = await fetch(`${API}/api/admin/users/${userId}`, {
    method: "DELETE",
    headers: await authHeaders(),
  });
  if (!r.ok) {
    const msg = await parseApiError(r);
    throw new Error(msg);
  }
}
