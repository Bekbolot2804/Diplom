import { useEffect, useState } from "react";
import { createTransaction, listTransactions, type Tx } from "../api";

export default function TransactionsPage() {
  const [rows, setRows] = useState<Tx[]>([]);
  const [amount, setAmount] = useState("25.50");
  const [merchant, setMerchant] = useState("demo-merchant");
  const [msg, setMsg] = useState("");

  const load = () =>
    listTransactions()
      .then(setRows)
      .catch(() => setMsg("Не удалось загрузить список"));

  useEffect(() => {
    load();
  }, []);

  const pay = async (e: React.FormEvent) => {
    e.preventDefault();
    setMsg("");
    try {
      await createTransaction(parseFloat(amount), merchant);
      setMsg("Платёж создан");
      await load();
    } catch {
      setMsg("Ошибка создания платежа");
    }
  };

  return (
    <div style={{ padding: "1rem", maxWidth: 960, margin: "0 auto" }}>
      <h1>Транзакции</h1>
      <div className="card" style={{ maxWidth: "100%" }}>
        <h2>Новый платёж</h2>
        <form onSubmit={pay} style={{ display: "flex", flexWrap: "wrap", gap: "0.75rem", alignItems: "flex-end" }}>
          <label>
            Сумма
            <br />
            <input value={amount} onChange={(e) => setAmount(e.target.value)} type="number" step="0.01" min="0.01" />
          </label>
          <label>
            Мерчант
            <br />
            <input value={merchant} onChange={(e) => setMerchant(e.target.value)} />
          </label>
          <button className="btn" type="submit">
            Оплатить
          </button>
        </form>
        {msg && <p className={msg.includes("Ошибка") ? "err" : ""}>{msg}</p>}
      </div>
      <div className="card" style={{ maxWidth: "100%", marginTop: "1rem" }}>
        <h2>История</h2>
        <div style={{ overflowX: "auto" }}>
          <table>
            <thead>
              <tr>
                <th>ID</th>
                <th>Сумма</th>
                <th>Мерчант</th>
                <th>Статус</th>
                <th>Банк</th>
                <th>ML p(fraud)</th>
                <th>ML фрод</th>
                <th>Spark</th>
                <th>Spark фрод</th>
                <th>Время</th>
              </tr>
            </thead>
            <tbody>
              {rows.map((t) => (
                <tr key={t.id}>
                  <td>{t.id}</td>
                  <td>{t.amount}</td>
                  <td>{t.merchant}</td>
                  <td>{t.status}</td>
                  <td>{t.bankStatus ?? "—"}</td>
                  <td>{t.mlFraudScore != null ? t.mlFraudScore.toFixed(3) : "—"}</td>
                  <td>{t.mlIsFraud == null ? "—" : t.mlIsFraud ? "да" : "нет"}</td>
                  <td>{t.sparkFraudScore != null ? t.sparkFraudScore.toFixed(3) : "—"}</td>
                  <td>{t.sparkIsFraud == null ? "—" : t.sparkIsFraud ? "да" : "нет"}</td>
                  <td>{new Date(t.createdAt).toLocaleString()}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
