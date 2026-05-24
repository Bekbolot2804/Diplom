import { useState } from "react";
import { useNavigate, Link } from "react-router-dom";
import { login, register, setToken } from "../api";

export default function LoginPage() {
  const nav = useNavigate();
  const [email, setEmail] = useState("user@example.com");
  const [password, setPassword] = useState("password");
  const [err, setErr] = useState("");
  const [mode, setMode] = useState<"login" | "register">("login");

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErr("");
    try {
      const token = mode === "login" ? await login(email, password) : await register(email, password);
      setToken(token);
      nav("/");
    } catch {
      setErr(mode === "login" ? "Ошибка входа" : "Регистрация не удалась");
    }
  };

  return (
    <div className="card">
      <h1>{mode === "login" ? "Вход" : "Регистрация"}</h1>
      <form onSubmit={submit}>
        <p>
          <label>
            Email
            <br />
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              required
              style={{ width: "100%", padding: "0.5rem" }}
            />
          </label>
        </p>
        <p>
          <label>
            Пароль (мин. 6 символов)
            <br />
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
              minLength={6}
              style={{ width: "100%", padding: "0.5rem" }}
            />
          </label>
        </p>
        {err && <p className="err">{err}</p>}
        <button className="btn" type="submit">
          {mode === "login" ? "Войти" : "Зарегистрироваться"}
        </button>
      </form>
      <p style={{ marginTop: "1rem" }}>
        <button
          type="button"
          className="btn"
          style={{ background: "#64748b" }}
          onClick={() => setMode(mode === "login" ? "register" : "login")}
        >
          {mode === "login" ? "Регистрация" : "Вход"}
        </button>
      </p>
      <p>
        <Link to="/">На главную</Link>
      </p>
    </div>
  );
}
