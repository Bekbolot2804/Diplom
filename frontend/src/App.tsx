import { Navigate, Route, Routes, Link, useNavigate } from "react-router-dom";
import { useEffect, useState } from "react";
import LoginPage from "./pages/LoginPage";
import TransactionsPage from "./pages/TransactionsPage";
import AdminPage from "./pages/AdminPage";
import { getToken, me, setToken, type Me } from "./api";

function Layout({ children }: { children: React.ReactNode }) {
  const nav = useNavigate();
  const [user, setUser] = useState<Me | null>(null);

  useEffect(() => {
    if (!getToken()) {
      setUser(null);
      return;
    }
    me()
      .then(setUser)
      .catch(() => setUser(null));
  }, []);

  const logout = () => {
    setToken(null);
    setUser(null);
    nav("/login");
  };

  return (
    <>
      <header className="nav">
        <strong>Шлюз</strong>
        <Link to="/">Транзакции</Link>
        {user?.role === "ADMIN" && <Link to="/admin">Админ</Link>}
        {user && (
          <span style={{ marginLeft: "1rem", opacity: 0.85 }}>
            {user.email} ({user.role})
          </span>
        )}
        {getToken() && (
          <button type="button" onClick={logout}>
            Выход
          </button>
        )}
      </header>
      {children}
    </>
  );
}

function Private({ children }: { children: React.ReactNode }) {
  if (!getToken()) return <Navigate to="/login" replace />;
  return <>{children}</>;
}

function AdminOnly({ children }: { children: React.ReactNode }) {
  const [ok, setOk] = useState<boolean | null>(null);
  useEffect(() => {
    me()
      .then((u) => setOk(u.role === "ADMIN"))
      .catch(() => setOk(false));
  }, []);
  if (ok === null) return <p className="card">Загрузка</p>;
  if (!ok) return <Navigate to="/" replace />;
  return <>{children}</>;
}

export default function App() {
  return (
    <Layout>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route
          path="/"
          element={
            <Private>
              <TransactionsPage />
            </Private>
          }
        />
        <Route
          path="/admin"
          element={
            <Private>
              <AdminOnly>
                <AdminPage />
              </AdminOnly>
            </Private>
          }
        />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </Layout>
  );
}
