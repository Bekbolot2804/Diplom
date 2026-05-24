import { useEffect, useState } from "react";
import { listBenchmarks, runBenchmark, type Benchmark } from "../api";

export default function AdminPage() {
  const [rows, setRows] = useState<Benchmark[]>([]);
  const [count, setCount] = useState(1000);
  const [ratio, setRatio] = useState(0.1);
  const [name, setName] = useState("jmeter-like");
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState("");

  const load = () =>
    listBenchmarks()
      .then(setRows)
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

  return (
    <div style={{ padding: "1rem", maxWidth: 960, margin: "0 auto" }}>
      <h1>Админ: бенчмарки ML</h1>
      <div className="card" style={{ maxWidth: "100%" }}>
        <p>
          Прогон вызывает ML-сервис <code>N</code> раз и сохраняет метрики (throughput, p95). Для Spark см. заметку в таблице
          и логи контейнера <code>antifraud-spark-job</code>.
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
        {err && <p className="err">{err}</p>}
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
