import { useCallback, useEffect, useMemo, useState } from 'react';
import { Pencil, Plus, Trash2, X } from 'lucide-react';
import { listAccounts } from '../api/accountsApi.js';
import { listCategories } from '../api/categoriesApi.js';
import { extractApiError } from '../api/client.js';
import {
  createTransaction,
  deleteTransaction,
  listTransactions,
  updateTransaction,
} from '../api/transactionsApi.js';
import AppLayout from '../components/AppLayout.jsx';

const TRANSACTION_TYPES = ['EXPENSE', 'INCOME', 'TRANSFER'];

function todayIso() {
  return new Date().toISOString().slice(0, 10);
}

export default function TransactionsPage() {
  const [accounts, setAccounts] = useState([]);
  const [categories, setCategories] = useState([]);
  const [pageData, setPageData] = useState({ items: [], page: 0, size: 15, totalElements: 0, totalPages: 0 });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [filterType, setFilterType] = useState('');
  const [filterAccountId, setFilterAccountId] = useState('');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const [page, setPage] = useState(0);

  const [editingId, setEditingId] = useState(null);
  const [txType, setTxType] = useState('EXPENSE');
  const [accountId, setAccountId] = useState('');
  const [targetAccountId, setTargetAccountId] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [amount, setAmount] = useState('');
  const [transactionDate, setTransactionDate] = useState(todayIso);
  const [description, setDescription] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const matchingCategories = useMemo(() => {
    if (txType === 'TRANSFER') return [];
    return categories.filter((c) => c.type === txType);
  }, [categories, txType]);

  const loadMetadata = useCallback(async () => {
    try {
      const [accData, catData] = await Promise.all([listAccounts(false), listCategories()]);
      setAccounts(accData);
      setCategories(catData);
      if (accData.length > 0) {
        setAccountId((prev) => prev || String(accData[0].id));
      }
    } catch (err) {
      setError(extractApiError(err, 'Could not load accounts and categories.'));
    }
  }, []);

  const loadTransactions = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await listTransactions({
        type: filterType || undefined,
        accountId: filterAccountId ? Number(filterAccountId) : undefined,
        startDate: startDate || undefined,
        endDate: endDate || undefined,
        page,
        size: 15,
      });
      setPageData(data);
    } catch (err) {
      setError(extractApiError(err, 'Could not load transactions.'));
    } finally {
      setLoading(false);
    }
  }, [filterType, filterAccountId, startDate, endDate, page]);

  useEffect(() => {
    loadMetadata();
  }, [loadMetadata]);

  useEffect(() => {
    loadTransactions();
  }, [loadTransactions]);

  useEffect(() => {
    if (txType === 'TRANSFER') {
      setCategoryId('');
      return;
    }
    const stillValid = matchingCategories.some((c) => String(c.id) === String(categoryId));
    if (!stillValid) {
      setCategoryId(matchingCategories.length > 0 ? String(matchingCategories[0].id) : '');
    }
  }, [txType, matchingCategories, categoryId]);

  function resetForm() {
    setEditingId(null);
    setTxType('EXPENSE');
    setAccountId(accounts.length > 0 ? String(accounts[0].id) : '');
    setTargetAccountId('');
    setAmount('');
    setTransactionDate(todayIso());
    setDescription('');
  }

  function startEdit(tx) {
    setEditingId(tx.id);
    setTxType(tx.type);
    setAccountId(String(tx.accountId));
    setTargetAccountId(tx.targetAccountId ? String(tx.targetAccountId) : '');
    setCategoryId(tx.categoryId ? String(tx.categoryId) : '');
    setAmount(String(tx.amount));
    setTransactionDate(tx.transactionDate);
    setDescription(tx.description || '');
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const payload = {
        accountId: Number(accountId),
        targetAccountId: txType === 'TRANSFER' && targetAccountId ? Number(targetAccountId) : null,
        categoryId: txType !== 'TRANSFER' && categoryId ? Number(categoryId) : null,
        type: txType,
        amount: Number(amount),
        description: description.trim() || null,
        transactionDate,
      };
      if (editingId) {
        await updateTransaction(editingId, payload);
      } else {
        await createTransaction(payload);
      }
      resetForm();
      await Promise.all([loadMetadata(), loadTransactions()]);
    } catch (err) {
      setError(extractApiError(err, 'Could not save transaction.'));
    } finally {
      setSubmitting(false);
    }
  }

  async function handleDelete(id) {
    setError('');
    try {
      await deleteTransaction(id);
      if (editingId === id) resetForm();
      await Promise.all([loadMetadata(), loadTransactions()]);
    } catch (err) {
      setError(extractApiError(err, 'Could not delete transaction.'));
    }
  }

  return (
    <AppLayout
      title="Transactions"
      subtitle="Record income, expenses, and transfers with automatic balance updates."
    >
      {error && <div className="alert-error">{error}</div>}

      <section className="card">
        <div className="section-header-row">
          <h3>{editingId ? 'Edit Transaction' : 'Record Transaction'}</h3>
          {editingId && (
            <button type="button" className="btn-secondary btn-sm" onClick={resetForm}>
              <X size={14} />
              <span>Cancel Edit</span>
            </button>
          )}
        </div>

        {accounts.length === 0 ? (
          <p className="muted" style={{ marginTop: '0.75rem' }}>
            Create at least one active account first before recording transactions.
          </p>
        ) : (
          <form onSubmit={handleSubmit} className="inline-form-grid">
            <label className="field">
              <span>Type</span>
              <select value={txType} onChange={(e) => setTxType(e.target.value)}>
                {TRANSACTION_TYPES.map((t) => (
                  <option key={t} value={t}>
                    {t}
                  </option>
                ))}
              </select>
            </label>

            <label className="field">
              <span>{txType === 'TRANSFER' ? 'From Account' : 'Account'}</span>
              <select value={accountId} onChange={(e) => setAccountId(e.target.value)} required>
                {accounts.map((acc) => (
                  <option key={acc.id} value={acc.id}>
                    {acc.name} ({acc.currency} {Number(acc.balance).toFixed(2)})
                  </option>
                ))}
              </select>
            </label>

            {txType === 'TRANSFER' ? (
              <label className="field">
                <span>To Account</span>
                <select
                  value={targetAccountId}
                  onChange={(e) => setTargetAccountId(e.target.value)}
                  required
                >
                  <option value="">Select destination...</option>
                  {accounts
                    .filter((acc) => String(acc.id) !== String(accountId))
                    .map((acc) => (
                      <option key={acc.id} value={acc.id}>
                        {acc.name} ({acc.currency})
                      </option>
                    ))}
                </select>
              </label>
            ) : (
              <label className="field">
                <span>Category</span>
                <select value={categoryId} onChange={(e) => setCategoryId(e.target.value)} required>
                  {matchingCategories.map((cat) => (
                    <option key={cat.id} value={cat.id}>
                      {cat.name}
                    </option>
                  ))}
                </select>
              </label>
            )}

            <label className="field">
              <span>Amount</span>
              <input
                type="number"
                min="0.01"
                step="0.01"
                value={amount}
                onChange={(e) => setAmount(e.target.value)}
                placeholder="0.00"
                required
              />
            </label>

            <label className="field">
              <span>Date</span>
              <input
                type="date"
                value={transactionDate}
                onChange={(e) => setTransactionDate(e.target.value)}
                required
              />
            </label>

            <label className="field">
              <span>Description</span>
              <input
                type="text"
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                maxLength={255}
                placeholder="Optional note"
              />
            </label>

            <div className="form-submit-cell">
              <button type="submit" className="btn-primary" disabled={submitting}>
                <Plus size={16} />
                <span>{submitting ? 'Saving...' : editingId ? 'Save Changes' : 'Add Transaction'}</span>
              </button>
            </div>
          </form>
        )}
      </section>

      <section className="card">
        <div className="section-header-row">
          <h3>History ({pageData.totalElements})</h3>
          <div className="filter-bar">
            <select
              value={filterType}
              onChange={(e) => {
                setFilterType(e.target.value);
                setPage(0);
              }}
              aria-label="Filter by type"
            >
              <option value="">All Types</option>
              {TRANSACTION_TYPES.map((t) => (
                <option key={t} value={t}>
                  {t}
                </option>
              ))}
            </select>

            <select
              value={filterAccountId}
              onChange={(e) => {
                setFilterAccountId(e.target.value);
                setPage(0);
              }}
              aria-label="Filter by account"
            >
              <option value="">All Accounts</option>
              {accounts.map((acc) => (
                <option key={acc.id} value={acc.id}>
                  {acc.name}
                </option>
              ))}
            </select>

            <input
              type="date"
              value={startDate}
              onChange={(e) => {
                setStartDate(e.target.value);
                setPage(0);
              }}
              aria-label="Start date"
            />
            <input
              type="date"
              value={endDate}
              onChange={(e) => {
                setEndDate(e.target.value);
                setPage(0);
              }}
              aria-label="End date"
            />
          </div>
        </div>

        {loading ? (
          <p className="muted" style={{ marginTop: '1rem' }}>
            Loading transactions...
          </p>
        ) : pageData.items.length === 0 ? (
          <p className="muted" style={{ marginTop: '1rem' }}>
            No transactions match the selected filters.
          </p>
        ) : (
          <>
            <div className="list-stack">
              {pageData.items.map((tx) => {
                const pillClass =
                  tx.type === 'INCOME'
                    ? 'pill-income'
                    : tx.type === 'EXPENSE'
                      ? 'pill-expense'
                      : '';
                const amountPrefix = tx.type === 'INCOME' ? '+' : tx.type === 'EXPENSE' ? '-' : '';

                return (
                  <article key={tx.id} className="list-row">
                    <div className="list-row-main">
                      <div>
                        <div className="row-title-group">
                          <span className={`pill ${pillClass}`}>{tx.type}</span>
                          <strong>
                            {tx.type === 'TRANSFER'
                              ? `${tx.accountName} → ${tx.targetAccountName}`
                              : tx.categoryName}
                          </strong>
                          <span className="muted" style={{ fontSize: '0.85rem' }}>
                            · {tx.transactionDate}
                          </span>
                        </div>
                        <p className="muted" style={{ fontSize: '0.86rem', marginTop: '0.25rem' }}>
                          {tx.accountName}
                          {tx.description ? ` — ${tx.description}` : ''}
                        </p>
                      </div>

                      <span className="amount-text">
                        {amountPrefix}
                        {tx.accountCurrency} {Number(tx.amount).toFixed(2)}
                      </span>
                    </div>

                    <div className="row-actions">
                      <button
                        type="button"
                        className="btn-secondary btn-sm"
                        onClick={() => startEdit(tx)}
                      >
                        <Pencil size={14} />
                        <span>Edit</span>
                      </button>
                      <button
                        type="button"
                        className="btn-danger btn-sm"
                        onClick={() => handleDelete(tx.id)}
                      >
                        <Trash2 size={14} />
                        <span>Delete</span>
                      </button>
                    </div>
                  </article>
                );
              })}
            </div>

            {pageData.totalPages > 1 && (
              <div className="pagination-row">
                <button
                  type="button"
                  className="btn-secondary btn-sm"
                  disabled={pageData.page <= 0}
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                >
                  Previous
                </button>
                <span className="muted" style={{ fontSize: '0.88rem' }}>
                  Page {pageData.page + 1} of {pageData.totalPages}
                </span>
                <button
                  type="button"
                  className="btn-secondary btn-sm"
                  disabled={pageData.page + 1 >= pageData.totalPages}
                  onClick={() => setPage((p) => p + 1)}
                >
                  Next
                </button>
              </div>
            )}
          </>
        )}
      </section>
    </AppLayout>
  );
}
