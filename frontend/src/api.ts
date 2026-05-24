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

export type Me = { email: string; role: string; accountId: number };

export async function me(): Promise<Me> {
  const r = await fetch(`${API}/api/auth/me`, { headers: await authHeaders() });
  if (!r.ok) throw new Error("unauthorized");
  return r.json();
}

export type Tx = {
  id: number;
  amount: string;
  merchant: string;
  status: string;
  bankStatus: string | null;
  mlFraudScore: number | null;
  mlIsFraud: boolean | null;
  sparkFraudScore: number | null;
  sparkIsFraud: boolean | null;
  createdAt: string;
};

export async function listTransactions(): Promise<Tx[]> {
  const r = await fetch(`${API}/api/transactions`, { headers: await authHeaders() });
  if (!r.ok) throw new Error("failed");
  return r.json();
}

export async function createTransaction(amount: number, merchant: string) {
  const r = await fetch(`${API}/api/transactions`, {
    method: "POST",
    headers: await authHeaders(),
    body: JSON.stringify({ amount, merchant }),
  });
  if (!r.ok) throw new Error("failed");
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
