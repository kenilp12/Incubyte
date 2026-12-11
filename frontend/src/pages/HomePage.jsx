import { useCallback, useEffect, useState } from 'react';
import { eventApi } from '../api/eventApi';
import ErrorBanner from '../components/ErrorBanner';
import EventCard from '../components/EventCard';
import { extractApiError } from '../utils/formatters';

export default function HomePage() {
  const [eventsData, setEventsData] = useState({
    content: [],
    page: 0,
    totalPages: 0,
    totalElements: 0,
    last: true,
  });
  const [searchInput, setSearchInput] = useState('');
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadEvents = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await eventApi.getEvents({ search: query, page, size: 9 });
      setEventsData(data);
    } catch (err) {
      setError(extractApiError(err, 'Failed to load events'));
    } finally {
      setLoading(false);
    }
  }, [query, page]);

  useEffect(() => {
    loadEvents();
  }, [loadEvents]);

  const handleSearch = (e) => {
    e.preventDefault();
    setPage(0);
    setQuery(searchInput);
  };

  const handleReset = () => {
    setSearchInput('');
    setQuery('');
    setPage(0);
  };

  return (
    <div>
      <section className="mb-8 rounded-2xl bg-gradient-to-r from-indigo-600 to-violet-600 px-6 py-8 text-white shadow-sm sm:px-8">
        <h1 className="text-2xl font-bold sm:text-3xl">Discover &amp; Book Live Events</h1>
        <p className="mt-2 max-w-2xl text-sm text-indigo-100">
          Browse workshops, tech conferences, and live performances with instant seat confirmation.
        </p>

        <form onSubmit={handleSearch} className="mt-5 flex flex-col gap-2.5 sm:flex-row">
          <input
            type="text"
            value={searchInput}
            onChange={(e) => setSearchInput(e.target.value)}
            placeholder="Search by event title or venue..."
            className="w-full rounded-lg bg-white px-4 py-2.5 text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-indigo-200 sm:max-w-md"
          />
          <div className="flex gap-2">
            <button
              type="submit"
              className="rounded-lg bg-slate-900 px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-slate-800"
            >
              Search
            </button>
            {query && (
              <button
                type="button"
                onClick={handleReset}
                className="rounded-lg bg-white/15 px-4 py-2.5 text-sm font-medium text-white transition hover:bg-white/25"
              >
                Clear
              </button>
            )}
          </div>
        </form>
      </section>

      <ErrorBanner message={error} onDismiss={() => setError('')} />

      {loading ? (
        <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {[1, 2, 3].map((item) => (
            <div key={item} className="h-52 animate-pulse rounded-2xl border border-slate-200 bg-white p-5" />
          ))}
        </div>
      ) : eventsData.content.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-12 text-center">
          <p className="text-base font-medium text-slate-700">No events found</p>
          <p className="mt-1 text-sm text-slate-500">
            {query ? `No events matched "${query}".` : 'Check back soon for upcoming events.'}
          </p>
        </div>
      ) : (
        <>
          <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {eventsData.content.map((event) => (
              <EventCard key={event.id} event={event} />
            ))}
          </div>

          {eventsData.totalPages > 1 && (
            <div className="mt-8 flex items-center justify-center gap-3">
              <button
                type="button"
                disabled={page === 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-50"
              >
                Previous
              </button>
              <span className="text-sm text-slate-600">
                Page {page + 1} of {eventsData.totalPages}
              </span>
              <button
                type="button"
                disabled={eventsData.last}
                onClick={() => setPage((p) => p + 1)}
                className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-50"
              >
                Next
              </button>
            </div>
          )}
        </>
      )}
    </div>
  );
}
