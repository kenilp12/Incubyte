import { useCallback, useEffect, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { eventApi } from '../api/eventApi';
import BookingModal from '../components/BookingModal';
import ErrorBanner from '../components/ErrorBanner';
import EventCard from '../components/EventCard';
import { useAuth } from '../context/AuthContext';
import { extractApiError, formatCurrency } from '../utils/formatters';

const INITIAL_FILTERS = {
  keyword: '',
  venue: '',
  category: '',
  startDate: '',
  endDate: '',
  minPrice: '',
  maxPrice: '',
};

export default function HomePage() {
  const { isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const [eventsData, setEventsData] = useState({
    content: [],
    page: 0,
    totalPages: 0,
    totalElements: 0,
    last: true,
  });
  const [draft, setDraft] = useState(INITIAL_FILTERS);
  const [applied, setApplied] = useState(INITIAL_FILTERS);
  const [showFilters, setShowFilters] = useState(false);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [accessDenied, setAccessDenied] = useState(() => location.state?.accessDenied || '');
  const [selectedEvent, setSelectedEvent] = useState(null);
  const [bookingSuccess, setBookingSuccess] = useState(null);

  useEffect(() => {
    if (location.state?.accessDenied) {
      setAccessDenied(location.state.accessDenied);
      navigate(location.pathname, { replace: true, state: {} });
    }
  }, [location.pathname, location.state, navigate]);

  const hasAdvancedFilters = (filters) =>
    Boolean(
      filters.venue.trim() ||
        filters.category.trim() ||
        filters.startDate ||
        filters.endDate ||
        filters.minPrice !== '' ||
        filters.maxPrice !== ''
    );

  const hasAnyFilter = hasAdvancedFilters(applied) || Boolean(applied.keyword.trim());

  const loadEvents = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = hasAdvancedFilters(applied)
        ? await eventApi.searchEvents({
            name: applied.keyword,
            venue: applied.venue,
            category: applied.category,
            startDate: applied.startDate,
            endDate: applied.endDate,
            minPrice: applied.minPrice,
            maxPrice: applied.maxPrice,
            page,
            size: 9,
          })
        : await eventApi.getEvents({ search: applied.keyword, page, size: 9 });
      setEventsData(data);
    } catch (err) {
      setError(extractApiError(err, 'Failed to load events'));
    } finally {
      setLoading(false);
    }
  }, [applied, page]);

  useEffect(() => {
    loadEvents();
  }, [loadEvents]);

  const validateRanges = (filters) => {
    if (filters.startDate && filters.endDate && filters.startDate > filters.endDate) {
      return 'Start date must be before or equal to end date.';
    }
    if (filters.minPrice !== '' && Number(filters.minPrice) < 0) {
      return 'Minimum price cannot be negative.';
    }
    if (filters.maxPrice !== '' && Number(filters.maxPrice) < 0) {
      return 'Maximum price cannot be negative.';
    }
    if (
      filters.minPrice !== '' &&
      filters.maxPrice !== '' &&
      Number(filters.minPrice) > Number(filters.maxPrice)
    ) {
      return 'Minimum price cannot be greater than maximum price.';
    }
    return '';
  };

  const handleSearch = (e) => {
    e.preventDefault();
    const validationError = validateRanges(draft);
    if (validationError) {
      setError(validationError);
      return;
    }
    setError('');
    setPage(0);
    setApplied(draft);
  };

  const handleReset = () => {
    setDraft(INITIAL_FILTERS);
    setApplied(INITIAL_FILTERS);
    setError('');
    setPage(0);
  };

  const handleBookClick = (event) => {
    if (!isAuthenticated) {
      navigate('/login', { state: { from: location } });
      return;
    }
    setSelectedEvent(event);
  };

  const handleBooked = (booking) => {
    setSelectedEvent(null);
    setBookingSuccess(booking);
    setEventsData((prev) => ({
      ...prev,
      content: prev.content.map((item) =>
        item.id === booking.eventId
          ? { ...item, availableSeats: item.availableSeats - booking.numberOfTickets }
          : item
      ),
    }));
  };

  return (
    <div>
      <section className="mb-8 rounded-2xl bg-gradient-to-r from-indigo-600 to-violet-600 px-6 py-8 text-white shadow-sm sm:px-8">
        <h1 className="text-2xl font-bold sm:text-3xl">Discover &amp; Book Live Events</h1>
        <p className="mt-2 max-w-2xl text-sm text-indigo-100">
          Browse upcoming workshops, conferences, and live shows with real-time seat availability.
        </p>

        <form onSubmit={handleSearch} className="mt-5 space-y-3">
          <div className="flex flex-col gap-2.5 sm:flex-row">
            <input
              type="text"
              value={draft.keyword}
              onChange={(e) => setDraft({ ...draft, keyword: e.target.value })}
              placeholder={
                showFilters
                  ? 'Filter by event name...'
                  : 'Search by name, venue, or category...'
              }
              className="w-full rounded-lg bg-white px-4 py-2.5 text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-indigo-200 sm:max-w-md"
            />
            <div className="flex flex-wrap gap-2">
              <button
                type="submit"
                className="rounded-lg bg-slate-900 px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-slate-800"
              >
                Search
              </button>
              <button
                type="button"
                onClick={() => setShowFilters((prev) => !prev)}
                className="rounded-lg bg-white/15 px-4 py-2.5 text-sm font-medium text-white transition hover:bg-white/25"
              >
                {showFilters ? 'Hide Filters' : 'Filters'}
              </button>
              {hasAnyFilter && (
                <button
                  type="button"
                  onClick={handleReset}
                  className="rounded-lg bg-white/15 px-4 py-2.5 text-sm font-medium text-white transition hover:bg-white/25"
                >
                  Clear
                </button>
              )}
            </div>
          </div>

          {showFilters && (
            <div className="grid gap-3 rounded-xl bg-white/10 p-4 sm:grid-cols-2 lg:grid-cols-3">
              <div>
                <label className="block text-xs font-medium text-indigo-100">Venue</label>
                <input
                  type="text"
                  value={draft.venue}
                  onChange={(e) => setDraft({ ...draft, venue: e.target.value })}
                  placeholder="e.g. Pune, Mumbai"
                  className="mt-1 w-full rounded-lg bg-white px-3 py-2 text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none"
                />
              </div>

              <div>
                <label className="block text-xs font-medium text-indigo-100">Category</label>
                <input
                  type="text"
                  value={draft.category}
                  onChange={(e) => setDraft({ ...draft, category: e.target.value })}
                  placeholder="e.g. Conference, Music"
                  className="mt-1 w-full rounded-lg bg-white px-3 py-2 text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none"
                />
              </div>

              <div className="grid grid-cols-2 gap-2">
                <div>
                  <label className="block text-xs font-medium text-indigo-100">From Date</label>
                  <input
                    type="date"
                    value={draft.startDate}
                    onChange={(e) => setDraft({ ...draft, startDate: e.target.value })}
                    className="mt-1 w-full rounded-lg bg-white px-2.5 py-2 text-sm text-slate-900 focus:outline-none"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-indigo-100">To Date</label>
                  <input
                    type="date"
                    value={draft.endDate}
                    onChange={(e) => setDraft({ ...draft, endDate: e.target.value })}
                    className="mt-1 w-full rounded-lg bg-white px-2.5 py-2 text-sm text-slate-900 focus:outline-none"
                  />
                </div>
              </div>

              <div className="grid grid-cols-2 gap-2 sm:col-span-2 lg:col-span-1">
                <div>
                  <label className="block text-xs font-medium text-indigo-100">Min Price (INR)</label>
                  <input
                    type="number"
                    min="0"
                    step="0.01"
                    value={draft.minPrice}
                    onChange={(e) => setDraft({ ...draft, minPrice: e.target.value })}
                    placeholder="0"
                    className="mt-1 w-full rounded-lg bg-white px-3 py-2 text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-indigo-100">Max Price (INR)</label>
                  <input
                    type="number"
                    min="0"
                    step="0.01"
                    value={draft.maxPrice}
                    onChange={(e) => setDraft({ ...draft, maxPrice: e.target.value })}
                    placeholder="5000"
                    className="mt-1 w-full rounded-lg bg-white px-3 py-2 text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none"
                  />
                </div>
              </div>
            </div>
          )}
        </form>
      </section>

      {bookingSuccess && (
        <div className="mb-4 flex items-center justify-between gap-3 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
          <span>
            Booking #{bookingSuccess.id} confirmed for <strong>{bookingSuccess.eventName}</strong> (
            {bookingSuccess.numberOfTickets} ticket(s), {formatCurrency(bookingSuccess.totalPrice)}).{' '}
            <Link to="/my-bookings" className="font-semibold underline">
              View My Bookings
            </Link>
          </span>
          <button
            type="button"
            onClick={() => setBookingSuccess(null)}
            className="font-semibold text-emerald-700 hover:text-emerald-900"
          >
            ✕
          </button>
        </div>
      )}

      <ErrorBanner message={accessDenied || error} onDismiss={() => { setAccessDenied(''); setError(''); }} />

      {loading ? (
        <div className="rounded-2xl border border-slate-200 bg-white p-12 text-center text-sm text-slate-500">
          Loading upcoming events...
        </div>
      ) : eventsData.content.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-12 text-center">
          <p className="text-base font-medium text-slate-700">No events found</p>
          <p className="mt-1 text-sm text-slate-500">
            {hasAnyFilter
              ? 'No upcoming events matched your current search or filter criteria.'
              : 'Check back soon for upcoming events.'}
          </p>
          {hasAnyFilter && (
            <button
              type="button"
              onClick={handleReset}
              className="mt-4 rounded-lg border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Reset Filters
            </button>
          )}
        </div>
      ) : (
        <>
          <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {eventsData.content.map((event) => (
              <EventCard key={event.id} event={event} onBook={handleBookClick} />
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

      {selectedEvent && (
        <BookingModal
          event={selectedEvent}
          onClose={() => setSelectedEvent(null)}
          onBooked={handleBooked}
        />
      )}
    </div>
  );
}
