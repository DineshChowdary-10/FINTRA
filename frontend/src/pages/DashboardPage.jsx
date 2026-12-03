import { useEffect, useState } from 'react';
import { LogOut, ShieldCheck, Wallet, ArrowLeftRight, PieChart } from 'lucide-react';
import apiClient from '../api/client.js';
import { useAuth } from '../context/AuthContext.jsx';

export default function DashboardPage() {
  const { user, logout } = useAuth();
  const [healthText, setHealthText] = useState('Checking API...');
  const [apiOnline, setApiOnline] = useState(false);

  useEffect(() => {
    apiClient
      .get('/health')
      .then((res) => {
        setApiOnline(true);
        setHealthText(`${res.data.service}: ${res.data.status}`);
      })
      .catch(() => {
        setApiOnline(false);
        setHealthText('Backend unreachable');
      });
  }, []);

  return (
    <main className="app-shell">
      <header className="topbar">
        <div>
          <h1>FINTRA</h1>
          <p className="muted">Welcome back, {user?.fullName}</p>
        </div>

        <div className="topbar-actions">
          <span className={`status-badge ${apiOnline ? 'status-ok' : 'status-pending'}`}>
            {healthText}
          </span>
          <button type="button" className="btn-secondary" onClick={logout}>
            <LogOut size={16} />
            <span>Sign Out</span>
          </button>
        </div>
      </header>

      <section className="card">
        <div className="card-title-row">
          <ShieldCheck size={20} color="var(--success)" />
          <h2>Authenticated Session</h2>
        </div>
        <p className="muted" style={{ marginTop: '0.5rem' }}>
          Signed in as <strong>{user?.email}</strong>. Your requests are authenticated with a stateless JWT.
        </p>
      </section>

      <section className="grid-3">
        <article className="card">
          <div className="card-title-row">
            <Wallet size={18} color="var(--accent)" />
            <h3>Accounts</h3>
          </div>
          <p className="muted" style={{ marginTop: '0.5rem' }}>
            Coming in Slice 2: Track bank, cash, savings, and card balances.
          </p>
        </article>

        <article className="card">
          <div className="card-title-row">
            <ArrowLeftRight size={18} color="var(--accent)" />
            <h3>Transactions</h3>
          </div>
          <p className="muted" style={{ marginTop: '0.5rem' }}>
            Coming in Slice 3: Record income, expenses, and transfers atomically.
          </p>
        </article>

        <article className="card">
          <div className="card-title-row">
            <PieChart size={18} color="var(--accent)" />
            <h3>Budgets & Analytics</h3>
          </div>
          <p className="muted" style={{ marginTop: '0.5rem' }}>
            Coming in Slice 4: Monthly spending limits and category breakdowns.
          </p>
        </article>
      </section>
    </main>
  );
}
