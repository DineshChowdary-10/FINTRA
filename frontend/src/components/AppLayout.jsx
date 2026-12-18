import { useEffect, useState } from 'react';
import { NavLink } from 'react-router-dom';
import { LogOut, LayoutDashboard, Wallet, Tags, ArrowLeftRight, PieChart } from 'lucide-react';
import apiClient from '../api/client.js';
import { useAuth } from '../context/AuthContext.jsx';

export default function AppLayout({ title, subtitle, children }) {
  const { user, logout } = useAuth();
  const [apiOnline, setApiOnline] = useState(false);
  const [healthText, setHealthText] = useState('Checking API...');

  useEffect(() => {
    let active = true;
    apiClient
      .get('/health')
      .then((res) => {
        if (!active) return;
        setApiOnline(true);
        setHealthText(`${res.data.service}: ${res.data.status}`);
      })
      .catch(() => {
        if (!active) return;
        setApiOnline(false);
        setHealthText('Backend unreachable');
      });
    return () => {
      active = false;
    };
  }, []);

  return (
    <main className="app-shell">
      <header className="topbar">
        <div>
          <h1>FINTRA</h1>
          <p className="muted">Signed in as {user?.fullName}</p>
        </div>

        <nav className="nav-links" aria-label="Primary">
          <NavLink
            to="/dashboard"
            className={({ isActive }) => `nav-link ${isActive ? 'nav-link-active' : ''}`}
          >
            <LayoutDashboard size={16} />
            <span>Dashboard</span>
          </NavLink>
          <NavLink
            to="/accounts"
            className={({ isActive }) => `nav-link ${isActive ? 'nav-link-active' : ''}`}
          >
            <Wallet size={16} />
            <span>Accounts</span>
          </NavLink>
          <NavLink
            to="/transactions"
            className={({ isActive }) => `nav-link ${isActive ? 'nav-link-active' : ''}`}
          >
            <ArrowLeftRight size={16} />
            <span>Transactions</span>
          </NavLink>
          <NavLink
            to="/categories"
            className={({ isActive }) => `nav-link ${isActive ? 'nav-link-active' : ''}`}
          >
            <Tags size={16} />
            <span>Categories</span>
          </NavLink>
          <NavLink
            to="/budgets"
            className={({ isActive }) => `nav-link ${isActive ? 'nav-link-active' : ''}`}
          >
            <PieChart size={16} />
            <span>Budgets</span>
          </NavLink>
        </nav>

        <div className="topbar-actions">
          /* {/* <span className={`status-badge ${apiOnline ? 'status-ok' : 'status-pending'}`}>
            {healthText}
          </span> */} */
          <button type="button" className="btn-secondary" onClick={logout}>
            <LogOut size={16} />
            <span>Sign Out</span>
          </button>
        </div>
      </header>

      {(title || subtitle) && (
        <section className="page-heading">
          {title && <h2>{title}</h2>}
          {subtitle && <p className="muted">{subtitle}</p>}
        </section>
      )}

      {children}
    </main>
  );
}
