import { useEffect, useState } from "react";
import {
  createTransaction,
  createTransfer,
  listTransferRecipients,
  listTransactions,
  type DemoProfile,
  type TransferRecipient,
  type Tx,
} from "../api";
import { useUser } from "../UserContext";

function txTypeLabel(txType?: string): string {
  switch (txType) {
    case "TRANSFER_OUT":
      return "Перевод →";
    case "TRANSFER_IN":
      return "Перевод ←";
    case "PAYMENT":
    default:
      return "Платёж";
  }
}

function counterpartyLabel(t: Tx): string {
  if (t.counterpartyEmail) return t.counterpartyEmail;
  return t.merchant;
}

export default function TransactionsPage() {
  const { user: profile, refreshMe } = useUser();
  const [rows, setRows] = useState<Tx[]>([]);
  const [amount, setAmount] = useState("25.50");
  const [merchant, setMerchant] = useState("demo-merchant");
  const [demoProfile, setDemoProfile] = useState<DemoProfile>("LEGIT");
  const [recipients, setRecipients] = useState<TransferRecipient[]>([]);
  const [recipientUserId, setRecipientUserId] = useState("");
  const [transferAmount, setTransferAmount] = useState("100");
  const [transferDemoProfile, setTransferDemoProfile] = useState<DemoProfile>("LEGIT");
  const [msg, setMsg] = useState("");

  const load = () =>
    listTransactions()
      .then((txs) => {
        setRows(txs);
        return refreshMe();
      })
      .catch(() => setMsg("Не удалось загрузить список"));

  useEffect(() => {
    load();
    listTransferRecipients()
      .then(setRecipients)
      .catch(() => {});
  }, []);

  const pay = async (e: React.FormEvent) => {
    e.preventDefault();
    setMsg("");
    try {
      const tx = await createTransaction(parseFloat(amount), merchant, demoProfile);
      if (tx.status === "FRAUD_BLOCKED" || tx.mlIsFraud) {
        setMsg(
          `Транзакция заблокирована антифродом (ML). Вероятность фрода: ${(tx.mlFraudScore ?? 0).toFixed(3)}. Списание не выполнено.`
        );
      } else if (tx.status === "FAILED") {
        setMsg("Платёж отклонён банком-эмулятором.");
      } else {
        setMsg("Платёж успешно создан.");
      }
      await load();
    } catch (err) {
      setMsg(err instanceof Error ? err.message : "Ошибка создания платежа");
    }
  };

  const transfer = async (e: React.FormEvent) => {
    e.preventDefault();
    setMsg("");
    const rid = parseInt(recipientUserId, 10);
    if (!rid) {
      setMsg("Выберите получателя");
      return;
    }
    try {
      const tx = await createTransfer(rid, parseFloat(transferAmount), transferDemoProfile);
      if (tx.status === "FRAUD_BLOCKED" || tx.mlIsFraud) {
        setMsg(
          `Перевод заблокирован антифродом (ML). Вероятность фрода: ${(tx.mlFraudScore ?? 0).toFixed(3)}. Списание не выполнено.`
        );
      } else {
        setMsg("Перевод выполнен.");
      }
      await load();
    } catch (err) {
      setMsg(err instanceof Error ? err.message : "Ошибка перевода");
    }
  };

  return (
    <div style={{ padding: "1rem", maxWidth: 960, margin: "0 auto" }}>
      <h1>Транзакции</h1>
      {profile?.fraudFrozen && (
        <p className="err" style={{ marginBottom: "1rem" }}>
          Счёт заморожен после проверки Spark. Платежи и переводы недоступны — обратитесь к администратору.
        </p>
      )}
      <div className="card" style={{ maxWidth: "100%" }}>
        <h2>Новый платёж</h2>
        <form onSubmit={pay} style={{ display: "flex", flexWrap: "wrap", gap: "0.75rem", alignItems: "flex-end" }}>
          <label>
            Сумма
            <br />
            <input
              value={amount}
              onChange={(e) => setAmount(e.target.value)}
              type="number"
              step="0.01"
              min="0.01"
              disabled={profile?.fraudFrozen}
            />
          </label>
          <label>
            Мерчант
            <br />
            <input
              value={merchant}
              onChange={(e) => setMerchant(e.target.value)}
              disabled={profile?.fraudFrozen}
            />
          </label>
          <fieldset style={{ border: "none", margin: 0, padding: 0 }}>
            <legend style={{ fontSize: "0.9rem" }}>Профиль для ML (демо)</legend>
            <label style={{ marginRight: "1rem" }}>
              <input
                type="radio"
                name="demoProfile"
                checked={demoProfile === "LEGIT"}
                onChange={() => setDemoProfile("LEGIT")}
                disabled={profile?.fraudFrozen}
              />{" "}
              Обычный платёж
            </label>
            <label>
              <input
                type="radio"
                name="demoProfile"
                checked={demoProfile === "FRAUD"}
                onChange={() => setDemoProfile("FRAUD")}
                disabled={profile?.fraudFrozen}
              />{" "}
              Демо: подозрительный профиль
            </label>
          </fieldset>
          <button className="btn" type="submit" disabled={profile?.fraudFrozen}>
            Оплатить
          </button>
        </form>
        <p style={{ fontSize: "0.85rem", opacity: 0.8, marginTop: "0.5rem" }}>
          Демо-режим подставляет обучающий фрод-профиль для ML; в проде признаки приходят из процессинга.
          Сумма платежа передаётся в признак Amount для модели.
        </p>
        {msg && (
          <p
            className={
              msg.includes("Ошибка") ||
              msg.includes("заблокирована") ||
              msg.includes("заморожен") ||
              msg.includes("Недостаточно")
                ? "err"
                : ""
            }
          >
            {msg}
          </p>
        )}
      </div>
      <div className="card" style={{ maxWidth: "100%", marginTop: "1rem" }}>
        <h2>Перевод пользователю</h2>
        <form
          onSubmit={transfer}
          style={{ display: "flex", flexWrap: "wrap", gap: "0.75rem", alignItems: "flex-end" }}
        >
          <label>
            Получатель
            <br />
            <select
              value={recipientUserId}
              onChange={(e) => setRecipientUserId(e.target.value)}
              disabled={profile?.fraudFrozen || recipients.length === 0}
            >
              <option value="">
                {recipients.length === 0 ? "Нет других пользователей" : "— выберите —"}
              </option>
              {recipients.map((r) => (
                <option key={r.userId} value={String(r.userId)}>
                  {r.email}
                </option>
              ))}
            </select>
          </label>
          <label>
            Сумма
            <br />
            <input
              value={transferAmount}
              onChange={(e) => setTransferAmount(e.target.value)}
              type="number"
              step="0.01"
              min="0.01"
              disabled={profile?.fraudFrozen}
            />
          </label>
          <fieldset style={{ border: "none", margin: 0, padding: 0 }}>
            <legend style={{ fontSize: "0.9rem" }}>Профиль для ML (демо)</legend>
            <label style={{ marginRight: "1rem" }}>
              <input
                type="radio"
                name="transferDemoProfile"
                checked={transferDemoProfile === "LEGIT"}
                onChange={() => setTransferDemoProfile("LEGIT")}
                disabled={profile?.fraudFrozen}
              />{" "}
              Обычный перевод
            </label>
            <label>
              <input
                type="radio"
                name="transferDemoProfile"
                checked={transferDemoProfile === "FRAUD"}
                onChange={() => setTransferDemoProfile("FRAUD")}
                disabled={profile?.fraudFrozen}
              />{" "}
              Демо: подозрительный профиль
            </label>
          </fieldset>
          <button
            className="btn"
            type="submit"
            disabled={profile?.fraudFrozen || recipients.length === 0}
          >
            Перевести
          </button>
        </form>
        <p style={{ fontSize: "0.85rem", opacity: 0.8, marginTop: "0.5rem" }}>
          Внутренний P2P между счетами пользователей. ML проверяет только исходящий перевод.
          Для демо зарегистрируйте второго USER (см. руководство по тестированию).
        </p>
      </div>
      <div className="card" style={{ maxWidth: "100%", marginTop: "1rem" }}>
        <h2>История</h2>
        <div style={{ overflowX: "auto" }}>
          <table>
            <thead>
              <tr>
                <th>ID</th>
                <th>Тип</th>
                <th>Сумма</th>
                <th>Контрагент</th>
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
                  <td>{txTypeLabel(t.txType)}</td>
                  <td>{t.amount}</td>
                  <td>{counterpartyLabel(t)}</td>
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
