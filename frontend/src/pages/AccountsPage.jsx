import { useCallback, useEffect, useState } from 'react';
import { Archive, Check, Pencil, Plus, RotateCcw, X } from 'lucide-react';
import {
  archiveAccount,
  createAccount,
  listAccounts,
  updateAccount,
} from '../api/accountsApi.js';
import { extractApiError } from '../api/client.js';
import AppLayout from '../components/AppLayout.jsx';

const ACCOUNT_TYPES = ['BANK', 'CASH', 'CARD', 'SAVINGS', 'INVESTMENT', 'OTHER'];

export default function AccountsPage() {
  const [accounts, setAccounts] = useState([]);
  const [includeArchived, setIncludeArchived] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [name, setName] = useState('');
  const [type, setType] = useState('BANK');
  const [initialBalance, setInitialBalance] = useState('0.00');
  const [currency, setCurrency] = useState('USD');
  const [creating, setCreating] = useState(false);

  const [editingId, setEditingId] = useState(null);
  const [editName, setEditName] = useState('');
  const [editType, setEditType] = useState('BANK');
  const [editCurrency, setEditCurrency] = useState('USD');
  const [savingId, setSavingId] = useState(null);

  const loadAccounts = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await listAccounts(includeArchived);
      setAccounts(data);
    } catch (err) {
      setError(extractApiError(err, 'Could not load accounts.'));
    } finally {
      setLoading(false);
    }
  }, [includeArchived]);

  useEffect(() => {
    loadAccounts();
  }, [loadAccounts]);

  async function handleCreate(event) {
    event.preventDefault();
    setError('');
    setCreating(true);
    try {
      await createAccount({
        name: name.trim(),
        type,
        initialBalance: Number(initialBalance),
        currency: currency.trim().toUpperCase(),
      });
      setName('');
      setType('BANK');
      setInitialBalance('0.00');
      setCurrency('USD');
      await loadAccounts();
    } catch (err) {
      setError(extractApiError(err, 'Could not create account.'));
    } finally {
      setCreating(false);
    }
  }

  function startEdit(account) {
    setEditingId(account.id);
    setEditName(account.name);
    setEditType(account.type);
    setEditCurrency(account.currency);
  }

  async function handleSaveEdit(account) {
    setError('');
    setSavingId(account.id);
    try {
      await updateAccount(account.id, {
        name: editName.trim(),
        type: editType,
        currency: editCurrency.trim().toUpperCase(),
        archived: account.archived,
      });
      setEditingId(null);
      await loadAccounts();
    } catch (err) {
      setError(extractApiError(err, 'Could not update account.'));
    } finally {
      setSavingId(null);
    }
  }

  async function handleArchive(account) {
    setError('');
    setSavingId(account.id);
    try {
      await archiveAccount(account.id);
      await loadAccounts();
    } catch (err) {
      setError(extractApiError(err, 'Could not archive account.'));
    } finally {
      setSavingId(null);
    }
  }

  async function handleRestore(account) {
    setError('');
    setSavingId(account.id);
    try {
      await updateAccount(account.id, {
        name: account.name,
        type: account.type,
        currency: account.currency,
        archived: false,
      });
      await loadAccounts();
    } catch (err) {
      setError(extractApiError(err, 'Could not restore account.'));
    } finally {
      setSavingId(null);
    }
  }

  const activeAccounts = accounts.filter((acc) => !acc.archived);
  const totalsByCurrency = activeAccounts.reduce((acc, item) => {
    const code = item.currency || 'USD';
    acc[code] = (acc[code] || 0) + Number(item.balance || 0);
    return acc;
  }, {});

  return (
    <AppLayout
      title="Accounts"
      subtitle="Manage your bank, cash, savings, card, and investment accounts."
    >
      {error && <div className="alert-error">{error}</div>}

      <section className="card">
        <h3>Add New Account</h3>
        <form onSubmit={handleCreate} className="inline-form-grid">
          <label className="field">
            <span>Account Name</span>
            <input
              type="text"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="Primary Checking"
              minLength={2}
              maxLength={100}
              required
            />
          </label>

          <label className="field">
            <span>Type</span>
            <select value={type} onChange={(e) => setType(e.target.value)}>
              {ACCOUNT_TYPES.map((t) => (
                <option key={t} value={t}>
                  {t}
                </option>
              ))}
            </select>
          </label>

          <label className="field">
            <span>Initial Balance</span>
            <input
              type="number"
              step="0.01"
              value={initialBalance}
              onChange={(e) => setInitialBalance(e.target.value)}
              required
            />
          </label>

          <label className="field">
            <span>Currency</span>
            <input
              type="text"
              value={currency}
              onChange={(e) => setCurrency(e.target.value.toUpperCase())}
              maxLength={3}
              pattern="[A-Za-z]{3}"
              placeholder="USD"
              required
            />
          </label>

          <div className="form-submit-cell">
            <button type="submit" className="btn-primary" disabled={creating}>
              <Plus size={16} />
              <span>{creating ? 'Adding...' : 'Add Account'}</span>
            </button>
          </div>
        </form>
      </section>

      <section className="card">
        <div className="section-header-row">
          <div>
            <h3>Your Accounts</h3>
            <p className="muted" style={{ fontSize: '0.9rem', marginTop: '0.25rem' }}>
              Active totals:{' '}
              {Object.keys(totalsByCurrency).length === 0
                ? 'No active accounts'
                : Object.entries(totalsByCurrency)
                    .map(([code, sum]) => `${code} ${sum.toFixed(2)}`)
                    .join(' · ')}
            </p>
          </div>

          <label className="checkbox-row">
            <input
              type="checkbox"
              checked={includeArchived}
              onChange={(e) => setIncludeArchived(e.target.checked)}
            />
            <span>Show archived</span>
          </label>
        </div>

        {loading ? (
          <p className="muted" style={{ marginTop: '1rem' }}>
            Loading accounts...
          </p>
        ) : accounts.length === 0 ? (
          <p className="muted" style={{ marginTop: '1rem' }}>
            No accounts yet. Add your first account above.
          </p>
        ) : (
          <div className="list-stack">
            {accounts.map((account) => {
              const isEditing = editingId === account.id;
              const isBusy = savingId === account.id;

              return (
                <article
                  key={account.id}
                  className={`list-row ${account.archived ? 'list-row-muted' : ''}`}
                >
                  {isEditing ? (
                    <div className="edit-row-grid">
                      <input
                        type="text"
                        value={editName}
                        onChange={(e) => setEditName(e.target.value)}
                        minLength={2}
                        maxLength={100}
                        aria-label="Edit account name"
                      />
                      <select
                        value={editType}
                        onChange={(e) => setEditType(e.target.value)}
                        aria-label="Edit account type"
                      >
                        {ACCOUNT_TYPES.map((t) => (
                          <option key={t} value={t}>
                            {t}
                          </option>
                        ))}
                      </select>
                      <input
                        type="text"
                        value={editCurrency}
                        onChange={(e) => setEditCurrency(e.target.value.toUpperCase())}
                        maxLength={3}
                        pattern="[A-Za-z]{3}"
                        aria-label="Edit currency"
                      />
                      <div className="row-actions">
                        <button
                          type="button"
                          className="btn-primary btn-sm"
                          disabled={isBusy}
                          onClick={() => handleSaveEdit(account)}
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
                          <span>Cancel</span>
                        </button>
                      </div>
                    </div>
                  ) : (
                    <>
                      <div className="list-row-main">
                        <div className="row-title-group">
                          <strong>{account.name}</strong>
                          <span className="pill">{account.type}</span>
                          {account.archived && <span className="pill pill-muted">ARCHIVED</span>}
                        </div>
                        <span className="amount-text">
                          {account.currency} {Number(account.balance).toFixed(2)}
                        </span>
                      </div>

                      <div className="row-actions">
                        <button
                          type="button"
                          className="btn-secondary btn-sm"
                          disabled={isBusy}
                          onClick={() => startEdit(account)}
                        >
                          <Pencil size={14} />
                          <span>Edit</span>
                        </button>
                        {account.archived ? (
                          <button
                            type="button"
                            className="btn-secondary btn-sm"
                            disabled={isBusy}
                            onClick={() => handleRestore(account)}
                          >
                            <RotateCcw size={14} />
                            <span>Restore</span>
                          </button>
                        ) : (
                          <button
                            type="button"
                            className="btn-danger btn-sm"
                            disabled={isBusy}
                            onClick={() => handleArchive(account)}
                          >
                            <Archive size={14} />
                            <span>Archive</span>
                          </button>
                        )}
                      </div>
                    </>
                  )}
                </article>
              );
            })}
          </div>
        )}
      </section>
    </AppLayout>
  );
}
