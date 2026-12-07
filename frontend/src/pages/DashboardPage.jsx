import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowDownRight, ArrowUpRight, PieChart, TrendingUp, Wallet } from 'lucide-react';
import { fetchAnalyticsSummary } from '../api/analyticsApi.js';
import { listBudgets } from '../api/budgetsApi.js';
import { extractApiError } from '../api/client.js';
import { listTransactions } from '../api/transactionsApi.js';
import AppLayout from '../components/AppLayout.jsx';
import { useAuth } from '../context/AuthContext.jsx';

function currentMonthYear() {
  return new Date().toISOString().slice(0, 7);
}

export default function DashboardPage() {
  const { user } = useAuth();
  const [monthYear, setMonthYear] = useState(currentMonthYear);
  const [summary, setSummary] = useState(null);
  const [budgets, setBudgets] = useState([]);
  const [recentTransactions, setRecentTransactions] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    Promise.all([
      fetchAnalyticsSummary(monthYear),
      listBudgets(monthYear),
      listTransactions({ page: 0, size: 5 }),
    ])
      .then(([summaryData, budgetData, txData]) => {
        if (!active) return;
        setSummary(summaryData);
        setBudgets(budgetData);
        setRecentTransactions(txData.items || []);
      })
      .catch((err) => {
        if (!active) return;
        setError(extractApiError(err, 'Could not load dashboard analytics.'));
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [monthYear]);

  const maxTrendValue = useMemo(() => {
    if (!summary?.monthlyTrend?.length) return 1;
    const peak = summary.monthlyTrend.reduce(
      (max, point) => Math.max(max, Number(point.income || 0), Number(point.expense || 0)),
      0
    );
    return peak > 0 ? peak : 1;
  }, [summary]);

  const totalCategorySpend = useMemo(() => {
    if (!summary?.categoryBreakdown?.length) return 0;
    return summary.categoryBreakdown.reduce((sum, item) => sum + Number(item.amount || 0), 0);
  }, [summary]);

  return (
    <AppLayout
      title="Financial Dashboard"
      subtitle={`Welcome back, ${user?.fullName || 'User'}. Track cashflow, category spending, and budgets.`}
    >
      <div className="section-header-row" style={{ marginTop: '1rem' }}>
        <span className="muted" style={{ fontSize: '0.9rem' }}>
          Showing analytics for <strong>{monthYear}</strong>
        </span>
        <label className="checkbox-row">
          <span>Month</span>
          <input
            type="month"
            value={monthYear}
            onChange={(e) => setMonthYear(e.target.value)}
            className="month-input"
          />
        </label>
      </div>

      {error && <div className="alert-error">{error}</div>}

      <section className="grid-3">
        <article className="card">
          <div className="card-title-row">
            <Wallet size={18} color="var(--accent)" />
            <h3>Total Balance</h3>
          </div>
          <p className="kpi-value">
            {loading ? '...' : Number(summary?.totalBalance || 0).toFixed(2)}
          </p>
          <p style={{ marginTop: '0.5rem', fontSize: '0.88rem' }}>
            <Link to="/accounts">Manage accounts →</Link>
          </p>
        </article>

        <article className="card">
          <div className="card-title-row">
            <ArrowUpRight size={18} color="var(--success)" />
            <h3>Monthly Income</h3>
          </div>
          <p className="kpi-value text-success">
            {loading ? '...' : `+${Number(summary?.totalIncome || 0).toFixed(2)}`}
          </p>
          <p className="muted" style={{ marginTop: '0.5rem', fontSize: '0.85rem' }}>
            {monthYear} inflow
          </p>
        </article>

        <article className="card">
          <div className="card-title-row">
            <ArrowDownRight size={18} color="var(--danger)" />
            <h3>Monthly Expense</h3>
          </div>
          <p className="kpi-value text-danger">
            {loading ? '...' : `-${Number(summary?.totalExpense || 0).toFixed(2)}`}
          </p>
          <p className="muted" style={{ marginTop: '0.5rem', fontSize: '0.85rem' }}>
            {monthYear} outflow
          </p>
        </article>

        <article className="card">
          <div className="card-title-row">
            <TrendingUp size={18} color="var(--accent)" />
            <h3>Net Cashflow</h3>
          </div>
          <p
            className={`kpi-value ${
              Number(summary?.netCashflow || 0) >= 0 ? 'text-success' : 'text-danger'
            }`}
          >
            {loading ? '...' : Number(summary?.netCashflow || 0).toFixed(2)}
          </p>
          <p style={{ marginTop: '0.5rem', fontSize: '0.88rem' }}>
            <Link to="/transactions">View transactions →</Link>
          </p>
        </article>
      </section>

      <section className="grid-2">
        <article className="card">
          <div className="section-header-row">
            <h3>6-Month Cashflow Trend</h3>
            <div className="row-title-group" style={{ fontSize: '0.8rem' }}>
              <span className="pill pill-income">Income</span>
              <span className="pill pill-expense">Expense</span>
            </div>
          </div>

          {loading || !summary ? (
            <p className="muted" style={{ marginTop: '1rem' }}>
              Loading cashflow chart...
            </p>
          ) : (
            <div className="chart-bars">
              {summary.monthlyTrend.map((point) => {
                const incomePct = Math.round((Number(point.income) / maxTrendValue) * 100);
                const expensePct = Math.round((Number(point.expense) / maxTrendValue) * 100);
                return (
                  <div key={point.monthYear} className="chart-col">
                    <div className="chart-pair">
                      <div
                        className="bar bar-income"
                        style={{ height: `${Math.max(incomePct, 4)}%` }}
                        title={`Income: ${Number(point.income).toFixed(2)}`}
                      />
                      <div
                        className="bar bar-expense"
                        style={{ height: `${Math.max(expensePct, 4)}%` }}
                        title={`Expense: ${Number(point.expense).toFixed(2)}`}
                      />
                    </div>
                    <span className="muted" style={{ fontSize: '0.75rem' }}>
                      {point.monthYear.slice(2)}
                    </span>
                  </div>
                );
              })}
            </div>
          )}
        </article>

        <article className="card">
          <div className="section-header-row">
            <h3>Spending by Category</h3>
            <Link to="/categories" style={{ fontSize: '0.88rem' }}>
              Categories →
            </Link>
          </div>

          {loading ? (
            <p className="muted" style={{ marginTop: '1rem' }}>
              Loading breakdown...
            </p>
          ) : !summary?.categoryBreakdown?.length ? (
            <p className="muted" style={{ marginTop: '1rem' }}>
              No expenses recorded in {monthYear}.
            </p>
          ) : (
            <div className="list-stack">
              {summary.categoryBreakdown.map((item) => {
                const pct =
                  totalCategorySpend > 0
                    ? Math.round((Number(item.amount) / totalCategorySpend) * 100)
                    : 0;
                return (
                  <div key={item.categoryId}>
                    <div className="section-header-row" style={{ fontSize: '0.88rem' }}>
                      <span>{item.categoryName}</span>
                      <span className="amount-text">
                        {Number(item.amount).toFixed(2)} ({pct}%)
                      </span>
                    </div>
                    <div className="progress-track">
                      <div className="progress-fill progress-ok" style={{ width: `${pct}%` }} />
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </article>
      </section>

      <section className="grid-2">
        <article className="card">
          <div className="section-header-row">
            <div className="card-title-row">
              <PieChart size={18} color="var(--accent)" />
              <h3>Budget Progress ({monthYear})</h3>
            </div>
            <Link to="/budgets" style={{ fontSize: '0.88rem' }}>
              Manage budgets →
            </Link>
          </div>

          {loading ? (
            <p className="muted" style={{ marginTop: '0.75rem' }}>
              Loading budgets...
            </p>
          ) : budgets.length === 0 ? (
            <p className="muted" style={{ marginTop: '0.75rem' }}>
              No budgets configured for {monthYear}.
            </p>
          ) : (
            <div className="list-stack">
              {budgets.map((b) => (
                <div key={b.id}>
                  <div className="section-header-row" style={{ fontSize: '0.88rem' }}>
                    <span>{b.categoryName}</span>
                    <span className={b.exceeded ? 'text-danger amount-text' : 'amount-text'}>
                      {Number(b.spentAmount).toFixed(2)} / {Number(b.limitAmount).toFixed(2)} (
                      {b.percentUsed.toFixed(0)}%)
                    </span>
                  </div>
                  <div className="progress-track">
                    <div
                      className={`progress-fill ${
                        b.exceeded
                          ? 'progress-danger'
                          : b.percentUsed >= 80
                            ? 'progress-warn'
                            : 'progress-ok'
                      }`}
                      style={{ width: `${Math.min(b.percentUsed, 100)}%` }}
                    />
                  </div>
                </div>
              ))}
            </div>
          )}
        </article>

        <article className="card">
          <div className="section-header-row">
            <h3>Recent Transactions</h3>
            <Link to="/transactions" style={{ fontSize: '0.88rem' }}>
              View all →
            </Link>
          </div>
          {loading ? (
            <p className="muted" style={{ marginTop: '0.75rem' }}>
              Loading recent activity...
            </p>
          ) : recentTransactions.length === 0 ? (
            <p className="muted" style={{ marginTop: '0.75rem' }}>
              No transactions recorded yet.
            </p>
          ) : (
            <div className="list-stack">
              {recentTransactions.map((tx) => (
                <article key={tx.id} className="list-row">
                  <div className="list-row-main">
                    <div className="row-title-group">
                      <span
                        className={`pill ${
                          tx.type === 'INCOME'
                            ? 'pill-income'
                            : tx.type === 'EXPENSE'
                              ? 'pill-expense'
                              : ''
                        }`}
                      >
                        {tx.type}
                      </span>
                      <strong>
                        {tx.type === 'TRANSFER'
                          ? `${tx.accountName} → ${tx.targetAccountName}`
                          : tx.categoryName}
                      </strong>
                      <span className="muted" style={{ fontSize: '0.85rem' }}>
                        · {tx.transactionDate}
                      </span>
                    </div>
                    <span className="amount-text">
                      {tx.type === 'INCOME' ? '+' : tx.type === 'EXPENSE' ? '-' : ''}
                      {tx.accountCurrency} {Number(tx.amount).toFixed(2)}
                    </span>
                  </div>
                </article>
              ))}
            </div>
          )}
        </article>
      </section>
    </AppLayout>
  );
}
