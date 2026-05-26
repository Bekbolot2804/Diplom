import { Navigate, Route, Routes, Link, useNavigate } from "react-router-dom";
import { useEffect, useState } from "react";
import LoginPage from "./pages/LoginPage";
import TransactionsPage from "./pages/TransactionsPage";
import AdminPage from "./pages/AdminPage";
import { getToken } from "./api";
import { UserProvider, useUser } from "./UserContext";

function Layout({ children }: { children: React.ReactNode }) {
  const nav = useNavigate();
  const { user, clearUser } = useUser();

  const logout = () => {
    clearUser();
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
            {user.balance != null && (
              <> · баланс {Number(user.balance).toFixed(2)} {user.currency ?? "USD"}</>
            )}
            {user.fraudFrozen && <> · <span className="err">заморожен</span></>}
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
  const { refreshMe } = useUser();
  useEffect(() => {
    refreshMe()
      .then((u) => setOk(u?.role === "ADMIN"))
      .catch(() => setOk(false));
  }, [refreshMe]);
  if (ok === null) return <p className="card">Загрузка</p>;
  if (!ok) return <Navigate to="/" replace />;
  return <>{children}</>;
}

export default function App() {
  return (
    <UserProvider>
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
    </UserProvider>
  );
}
