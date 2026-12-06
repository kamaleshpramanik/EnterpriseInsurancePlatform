import { useCallback, useEffect, useState } from 'react';
import { core, errorMessage } from './api';
import type { Page } from './types';

/** Loads a paged list from the core API and reloads when the query changes. */
export function usePaged<T>(path: string, params: Record<string, string | number | undefined>) {
  const [page, setPage] = useState(0);
  const [data, setData] = useState<Page<T> | null>(null);
  const [error, setError] = useState<string | null>(null);
  const key = JSON.stringify(params);

  const reload = useCallback(() => {
    const clean = Object.fromEntries(Object.entries(params).filter(([, v]) => v !== undefined && v !== ''));
    core.get<Page<T>>(path, { params: { ...clean, page, size: 15 } })
      .then((r) => { setData(r.data); setError(null); })
      .catch((e) => setError(errorMessage(e)));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [path, key, page]);

  useEffect(() => { reload(); }, [reload]);
  useEffect(() => { setPage(0); }, [key]);

  return { data, error, page, setPage, reload };
}
