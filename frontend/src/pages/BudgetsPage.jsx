import { useCallback, useEffect, useState } from 'react';
import { AlertTriangle, Check, Pencil, Plus, Trash2, X } from 'lucide-react';
import { createBudget, deleteBudget, listBudgets, updateBudget } from '../api/budgetsApi.js';
import { listCategories } from '../api/categoriesApi.js';
import { extractApiError } from '../api/client.js';
import AppLayout from '../components/AppLayout.jsx';

function currentMonthYear() {
  return new Date().toISOString().slice(0, 7);
}

export default function BudgetsPage() {
  const [monthYear, setMonthYear] = useState(currentMonthYear);
  const [budgets, setBudgets] = useState([]);
  const [expenseCategories, setExpenseCategories] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [categoryId, setCategoryId] = useState('');
  const [limitAmount, setLimitAmount] = useState('');
  const [creating, setCreating] = useState(false);

  const [editingId, setEditingId] = useState(null);
  const [editLimit, setEditLimit] = useState('');
  const [busyId, setBusyId] = useState(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [budgetList, catList] = await Promise.all([
        listBudgets(monthYear),
        listCategories('EXPENSE'),
      ]);
      setBudgets(budgetList);
      setExpenseCategories(catList);
      if (catList.length > 0 && !categoryId) {
        setCategoryId(String(catList[0].id));
      }
    } catch (err) {
      setError(extractApiError(err, 'Could not load budgets.'));
    } finally {
      setLoading(false);
    }
  }, [monthYear, categoryId]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  async function handleCreate(event) {
    event.preventDefault();
    setError('');
    setCreating(true);
    try {
      await createBudget({
        categoryId: Number(categoryId),
        monthYear,
        limitAmount: Number(limitAmount),
      });
      setLimitAmount('');
      await loadData();
    } catch (err) {
      setError(extractApiError(err, 'Could not create budget.'));
    } finally {
      setCreating(false);
    }
  }

  async function handleSaveEdit(budget) {
    setError('');
    setBusyId(budget.id);
    try {
      await updateBudget(budget.id, {
        categoryId: budget.categoryId,
        monthYear: budget.monthYear,
        limitAmount: Number(editLimit),
      });
      setEditingId(null);
      await loadData();
    } catch (err) {
      setError(extractApiError(err, 'Could not update budget.'));
    } finally {
      setBusyId(null);
    }
  }

  async function handleDelete(budgetId) {
    setError('');
    setBusyId(budgetId);
    try {
      await deleteBudget(budgetId);
      await loadData();
    } catch (err) {
      setError(extractApiError(err, 'Could not delete budget.'));
    } finally {
      setBusyId(null);
    }
  }

  return (
    <AppLayout
      title="Budgets"
      subtitle="Set monthly spending limits by expense category and track progress."
    >
      {error && <div className="alert-error">{error}</div>}

      <section className="card">
        <div className="section-header-row">
          <h3>Set Monthly Budget</h3>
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

        {expenseCategories.length === 0 ? (
          <p className="muted" style={{ marginTop: '0.75rem' }}>
            Create an EXPENSE category first to set a budget.
          </p>
        ) : (
          <form onSubmit={handleCreate} className="inline-form-grid">
            <label className="field">
              <span>Expense Category</span>
              <select value={categoryId} onChange={(e) => setCategoryId(e.target.value)} required>
                {expenseCategories.map((cat) => (
                  <option key={cat.id} value={cat.id}>
                    {cat.name}
                  </option>
                ))}
              </select>
            </label>

            <label className="field">
              <span>Monthly Limit</span>
              <input
                type="number"
                min="0.01"
                step="0.01"
                value={limitAmount}
                onChange={(e) => setLimitAmount(e.target.value)}
                placeholder="300.00"
                required
              />
            </label>

            <div className="form-submit-cell">
              <button type="submit" className="btn-primary" disabled={creating}>
                <Plus size={16} />
                <span>{creating ? 'Saving...' : 'Add Budget'}</span>
              </button>
            </div>
          </form>
        )}
      </section>

      <section className="card">
        <h3>Budgets for {monthYear}</h3>

        {loading ? (
          <p className="muted" style={{ marginTop: '1rem' }}>
            Loading budgets...
          </p>
        ) : budgets.length === 0 ? (
          <p className="muted" style={{ marginTop: '1rem' }}>
            No budgets set for {monthYear} yet.
          </p>
        ) : (
          <div className="list-stack">
            {budgets.map((budget) => {
              const isEditing = editingId === budget.id;
              const isBusy = busyId === budget.id;
              const barWidth = Math.min(Math.max(budget.percentUsed, 0), 100);
              const barTone = budget.exceeded
                ? 'progress-danger'
                : budget.percentUsed >= 80
                  ? 'progress-warn'
                  : 'progress-ok';

              return (
                <article key={budget.id} className="budget-card">
                  <div className="section-header-row">
                    <div className="row-title-group">
                      <strong>{budget.categoryName}</strong>
                      {budget.exceeded && (
                        <span className="pill pill-expense" style={{ display: 'inline-flex', alignItems: 'center', gap: '0.25rem' }}>
                          <AlertTriangle size={12} />
                          Over Budget
                        </span>
                      )}
                    </div>

                    {isEditing ? (
                      <div className="row-actions">
                        <input
                          type="number"
                          min="0.01"
                          step="0.01"
                          value={editLimit}
                          onChange={(e) => setEditLimit(e.target.value)}
                          className="month-input"
                          style={{ width: '120px' }}
                          aria-label="Edit budget limit"
                        />
                        <button
                          type="button"
                          className="btn-primary btn-sm"
                          disabled={isBusy}
                          onClick={() => handleSaveEdit(budget)}
                        >
                          <Check size={14} />
                          <span>Save</span>
                        </button>
                        <button
                          type="button"
                          className="btn-secondary btn-sm"
                          disabled={isBusy}
                          onClick={() => setEditingId(null)}
                        >
                          <X size={14} />
                        </button>
                      </div>
                    ) : (
                      <div className="row-actions">
                        <span className="amount-text">
                          {Number(budget.spentAmount).toFixed(2)} / {Number(budget.limitAmount).toFixed(2)}
                        </span>
                        <button
                          type="button"
                          className="btn-secondary btn-sm"
                          disabled={isBusy}
                          onClick={() => {
                            setEditingId(budget.id);
                            setEditLimit(String(budget.limitAmount));
                          }}
                        >
                          <Pencil size={14} />
                          <span>Edit</span>
                        </button>
                        <button
                          type="button"
                          className="btn-danger btn-sm"
                          disabled={isBusy}
                          onClick={() => handleDelete(budget.id)}
                        >
                          <Trash2 size={14} />
                        </button>
                      </div>
                    )}
                  </div>

                  <div className="progress-track">
                    <div className={`progress-fill ${barTone}`} style={{ width: `${barWidth}%` }} />
                  </div>

                  <div className="section-header-row" style={{ marginTop: '0.45rem', fontSize: '0.85rem' }}>
                    <span className="muted">{budget.percentUsed.toFixed(1)}% used</span>
                    <span className={budget.exceeded ? 'text-danger' : 'muted'}>
                      {budget.exceeded
                        ? `Exceeded by ${Math.abs(Number(budget.remainingAmount)).toFixed(2)}`
                        : `${Number(budget.remainingAmount).toFixed(2)} remaining`}
                    </span>
                  </div>
                </article>
              );
            })}
          </div>
        )}
      </section>
    </AppLayout>
  );
}
