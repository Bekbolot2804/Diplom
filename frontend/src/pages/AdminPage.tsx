import { useEffect, useState } from "react";
import {
  deleteAdminUser,
  listAdminUsers,
  listBenchmarks,
  runBenchmark,
  unfreezeUser,
  updateAdminUserBalance,
  type AdminUser,
  type Benchmark,
} from "../api";

export default function AdminPage() {
  const [rows, setRows] = useState<Benchmark[]>([]);
  const [users, setUsers] = useState<AdminUser[]>([]);
  const [balanceEdits, setBalanceEdits] = useState<Record<number, string>>({});
  const [count, setCount] = useState(1000);
  const [ratio, setRatio] = useState(0.1);
  const [name, setName] = useState("jmeter-like");
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState("");

  const load = () =>
    Promise.all([listBenchmarks(), listAdminUsers()])
      .then(([b, u]) => {
        setRows(b);
        setUsers(u);
        setBalanceEdits(
          Object.fromEntries(u.map((x) => [x.id, String(Number(x.balance).toFixed(2))]))
        );
      })
      .catch(() => setErr("Нет доступа или ошибка API"));

  useEffect(() => {
    load();
  }, []);

  const run = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setErr("");
    try {
      await runBenchmark(count, ratio, name);
      await load();
    } catch {
      setErr("Ошибка запуска бенчмарка");
    } finally {
      setBusy(false);
    }
  };

  const doUnfreeze = async (userId: number) => {
    setErr("");
    try {
      await unfreezeUser(userId);
      await load();
    } catch {
      setErr("Не удалось разблокировать пользователя");
    }
  };

  const saveBalance = async (userId: number) => {
    setErr("");
    const raw = balanceEdits[userId];
    const value = parseFloat(raw);
    if (Number.isNaN(value) || value < 0) {
      setErr("Баланс должен быть числом ≥ 0");
      return;
    }
    try {
      await updateAdminUserBalance(userId, value);
      await load();
    } catch (e) {
      setErr(e instanceof Error ? e.message : "Не удалось обновить баланс");
    }
  };

  const doDelete = async (u: AdminUser) => {
    if (!window.confirm(`Удалить пользователя ${u.email}? Все его транзакции будут удалены.`)) {
      return;
    }
    setErr("");
    try {
      await deleteAdminUser(u.id);
      await load();
    } catch (e) {
      setErr(e instanceof Error ? e.message : "Не удалось удалить пользователя");
    }
  };

  return (
    <div style={{ padding: "1rem", maxWidth: 1100, margin: "0 auto" }}>
      <h1>Админ</h1>
      <div className="card" style={{ maxWidth: "100%", marginBottom: "1rem" }}>
        <h2>Пользователи</h2>
        <p style={{ fontSize: "0.9rem" }}>
          Заморозка: Spark выставил <code>spark_is_fraud</code> и скор ≥ 0.9. Удаление доступно только для
          USER (транзакции удаляются каскадом). Учётные записи ADMIN удалить нельзя.
        </p>
        {err && <p className="err">{err}</p>}
        <div style={{ overflowX: "auto" }}>
          <table>
            <thead>
              <tr>
                <th>ID</th>
                <th>Email</th>
                <th>Роль</th>
                <th>Баланс</th>
                <th>Заморожен</th>
                <th>Причина</th>
                <th>Действия</th>
              </tr>
            </thead>
            <tbody>
              {users.map((u) => (
                <tr key={u.id}>
                  <td>{u.id}</td>
                  <td>{u.email}</td>
                  <td>{u.role}</td>
                  <td>
                    <input
                      type="number"
                      step="0.01"
                      min="0"
                      style={{ width: "7rem", marginRight: "0.25rem" }}
                      value={balanceEdits[u.id] ?? ""}
                      onChange={(e) =>
                        setBalanceEdits((prev) => ({ ...prev, [u.id]: e.target.value }))
                      }
                    />
                    {u.currency}
                  </td>
                  <td>{u.fraudFrozen ? "да" : "нет"}</td>
                  <td style={{ maxWidth: 200 }}>{u.fraudFrozenReason ?? "—"}</td>
                  <td style={{ whiteSpace: "nowrap" }}>
                    <button
                      type="button"
                      className="btn"
                      style={{ marginRight: "0.35rem" }}
                      onClick={() => saveBalance(u.id)}
                    >
                      Сохранить
                    </button>
                    {u.fraudFrozen && (
                      <button
                        type="button"
                        className="btn"
                        style={{ marginRight: "0.35rem" }}
                        onClick={() => doUnfreeze(u.id)}
                      >
                        Разблокировать
                      </button>
                    )}
                    {u.role !== "ADMIN" && (
                      <button
                        type="button"
                        className="btn"
                        style={{ background: "#b91c1c" }}
                        onClick={() => doDelete(u)}
                      >
                        Удалить
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
      <div className="card" style={{ maxWidth: "100%" }}>
        <h2>Бенчмарки ML</h2>
        <p>
          Прогон вызывает ML-сервис <code>N</code> раз и сохраняет метрики (throughput, p95). Для Spark см. логи{" "}
          <code>antifraud-spark-job</code>.
        </p>
        <form onSubmit={run} style={{ display: "flex", flexWrap: "wrap", gap: "1rem", alignItems: "flex-end" }}>
          <label>
            N запросов
            <br />
            <input type="number" min={1} max={2000000} value={count} onChange={(e) => setCount(+e.target.value)} />
          </label>
          <label>
            Доля «фродовых» векторов
            <br />
            <input type="number" step={0.05} min={0} max={1} value={ratio} onChange={(e) => setRatio(+e.target.value)} />
          </label>
          <label>
            Имя прогона
            <br />
            <input value={name} onChange={(e) => setName(e.target.value)} />
          </label>
          <button className="btn" type="submit" disabled={busy}>
            {busy ? "Выполняется…" : "Запустить"}
          </button>
        </form>
      </div>
      <div className="card" style={{ maxWidth: "100%", marginTop: "1rem" }}>
        <h2>Последние прогоны</h2>
        <div style={{ overflowX: "auto" }}>
          <table>
            <thead>
              <tr>
                <th>ID</th>
                <th>Имя</th>
                <th>N</th>
                <th>Длительность (мс)</th>
                <th>TPS</th>
                <th>ML avg (мс)</th>
                <th>ML p95 (мс)</th>
                <th>Spark</th>
                <th>Время</th>
              </tr>
            </thead>
            <tbody>
              {rows.map((r) => (
                <tr key={r.id}>
                  <td>{r.id}</td>
                  <td>{r.name}</td>
                  <td>{r.transactionCount}</td>
                  <td>{r.durationMs ?? "—"}</td>
                  <td>{r.throughputTps != null ? r.throughputTps.toFixed(2) : "—"}</td>
                  <td>{r.mlAvgLatencyMs != null ? r.mlAvgLatencyMs.toFixed(2) : "—"}</td>
                  <td>{r.mlP95LatencyMs != null ? r.mlP95LatencyMs.toFixed(2) : "—"}</td>
                  <td style={{ maxWidth: 220 }}>{r.sparkNote ?? "—"}</td>
                  <td>{new Date(r.createdAt).toLocaleString()}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
