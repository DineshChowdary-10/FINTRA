import { useCallback, useEffect, useState } from 'react';
import { Check, Pencil, Plus, Trash2, X } from 'lucide-react';
import {
  createCategory,
  deleteCategory,
  listCategories,
  updateCategory,
} from '../api/categoriesApi.js';
import { extractApiError } from '../api/client.js';
import AppLayout from '../components/AppLayout.jsx';

const CATEGORY_TYPES = ['EXPENSE', 'INCOME'];

export default function CategoriesPage() {
  const [categories, setCategories] = useState([]);
  const [filterType, setFilterType] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [name, setName] = useState('');
  const [type, setType] = useState('EXPENSE');
  const [creating, setCreating] = useState(false);

  const [editingId, setEditingId] = useState(null);
  const [editName, setEditName] = useState('');
  const [editType, setEditType] = useState('EXPENSE');
  const [busyId, setBusyId] = useState(null);

  const loadCategories = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await listCategories(filterType || undefined);
      setCategories(data);
    } catch (err) {
      setError(extractApiError(err, 'Could not load categories.'));
    } finally {
      setLoading(false);
    }
  }, [filterType]);

  useEffect(() => {
    loadCategories();
  }, [loadCategories]);

  async function handleCreate(event) {
    event.preventDefault();
    setError('');
    setCreating(true);
    try {
      await createCategory({ name: name.trim(), type });
      setName('');
      await loadCategories();
    } catch (err) {
      setError(extractApiError(err, 'Could not create category.'));
    } finally {
      setCreating(false);
    }
  }

  function startEdit(category) {
    setEditingId(category.id);
    setEditName(category.name);
    setEditType(category.type);
  }

  async function handleSaveEdit(categoryId) {
    setError('');
    setBusyId(categoryId);
    try {
      await updateCategory(categoryId, { name: editName.trim(), type: editType });
      setEditingId(null);
      await loadCategories();
    } catch (err) {
      setError(extractApiError(err, 'Could not update category.'));
    } finally {
      setBusyId(null);
    }
  }

  async function handleDelete(categoryId) {
    setError('');
    setBusyId(categoryId);
    try {
      await deleteCategory(categoryId);
      await loadCategories();
    } catch (err) {
      setError(extractApiError(err, 'Could not delete category.'));
    } finally {
      setBusyId(null);
    }
  }

  return (
    <AppLayout
      title="Categories"
      subtitle="Organize your income and expense categories."
    >
      {error && <div className="alert-error">{error}</div>}

      <section className="card">
        <h3>Add Custom Category</h3>
        <form onSubmit={handleCreate} className="inline-form-grid">
          <label className="field">
            <span>Category Name</span>
            <input
              type="text"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="Groceries"
              minLength={2}
              maxLength={80}
              required
            />
          </label>

          <label className="field">
            <span>Type</span>
            <select value={type} onChange={(e) => setType(e.target.value)}>
              {CATEGORY_TYPES.map((t) => (
                <option key={t} value={t}>
                  {t}
                </option>
              ))}
            </select>
          </label>

          <div className="form-submit-cell">
            <button type="submit" className="btn-primary" disabled={creating}>
              <Plus size={16} />
              <span>{creating ? 'Adding...' : 'Add Category'}</span>
            </button>
          </div>
        </form>
      </section>

      <section className="card">
        <div className="section-header-row">
          <h3>Your Categories ({categories.length})</h3>
          <div className="filter-tabs" role="tablist" aria-label="Category type filter">
            {[
              { label: 'All', value: '' },
              { label: 'Income', value: 'INCOME' },
              { label: 'Expense', value: 'EXPENSE' },
            ].map((tab) => (
              <button
                key={tab.label}
                type="button"
                className={`tab-btn ${filterType === tab.value ? 'tab-btn-active' : ''}`}
                onClick={() => setFilterType(tab.value)}
              >
                {tab.label}
              </button>
            ))}
          </div>
        </div>

        {loading ? (
          <p className="muted" style={{ marginTop: '1rem' }}>
            Loading categories...
          </p>
        ) : categories.length === 0 ? (
          <p className="muted" style={{ marginTop: '1rem' }}>
            No categories found for this filter.
          </p>
        ) : (
          <div className="list-stack">
            {categories.map((category) => {
              const isEditing = editingId === category.id;
              const isBusy = busyId === category.id;

              return (
                <article key={category.id} className="list-row">
                  {isEditing ? (
                    <div className="edit-row-grid">
                      <input
                        type="text"
                        value={editName}
                        onChange={(e) => setEditName(e.target.value)}
                        minLength={2}
                        maxLength={80}
                        aria-label="Edit category name"
                      />
                      <select
                        value={editType}
                        onChange={(e) => setEditType(e.target.value)}
                        aria-label="Edit category type"
                      >
                        {CATEGORY_TYPES.map((t) => (
                          <option key={t} value={t}>
                            {t}
                          </option>
                        ))}
                      </select>
                      <div className="row-actions">
                        <button
                          type="button"
                          className="btn-primary btn-sm"
                          disabled={isBusy}
                          onClick={() => handleSaveEdit(category.id)}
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
                          <strong>{category.name}</strong>
                          <span
                            className={`pill ${
                              category.type === 'INCOME' ? 'pill-income' : 'pill-expense'
                            }`}
                          >
                            {category.type}
                          </span>
                        </div>
                      </div>

                      <div className="row-actions">
                        <button
                          type="button"
                          className="btn-secondary btn-sm"
                          disabled={isBusy}
                          onClick={() => startEdit(category)}
                        >
                          <Pencil size={14} />
                          <span>Edit</span>
                        </button>
                        <button
                          type="button"
                          className="btn-danger btn-sm"
                          disabled={isBusy}
                          onClick={() => handleDelete(category.id)}
                        >
                          <Trash2 size={14} />
                          <span>Delete</span>
                        </button>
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
