import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { eventApi } from '../api/eventApi';
import BookingModal from '../components/BookingModal';
import ErrorBanner from '../components/ErrorBanner';
import { useAuth } from '../context/AuthContext';
import { extractApiError, formatCurrency, formatDateTime } from '../utils/formatters';

export default function EventDetailsPage() {
  const { id } = useParams();
  const { isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const [event, setEvent] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [showModal, setShowModal] = useState(false);
  const [bookingSuccess, setBookingSuccess] = useState(null);

  useEffect(() => {
    setLoading(true);
    setError('');
    eventApi
      .getEventById(id)
      .then(setEvent)
      .catch((err) => setError(extractApiError(err, 'Could not load event details')))
      .finally(() => setLoading(false));
  }, [id]);

  const handleBookClick = () => {
    if (!isAuthenticated) {
      navigate('/login', { state: { from: location } });
      return;
    }
    setShowModal(true);
  };

  const handleBooked = (booking) => {
    setShowModal(false);
    setBookingSuccess(booking);
    setEvent((prev) =>
      prev ? { ...prev, availableSeats: prev.availableSeats - booking.numberOfTickets } : prev
    );
  };

  if (loading) {
    return <div className="py-16 text-center text-sm text-slate-500">Loading event...</div>;
  }

  if (error && !event) {
    return (
      <div className="mx-auto max-w-2xl">
        <ErrorBanner message={error} />
        <Link to="/" className="text-sm font-medium text-indigo-600 hover:text-indigo-700">
          ← Back to Events
        </Link>
      </div>
    );
  }

  const isPast = new Date(event.eventDateTime) < new Date();
  const soldOut = event.availableSeats <= 0;

  return (
    <div className="mx-auto max-w-3xl">
      <Link to="/" className="inline-block text-sm font-medium text-indigo-600 hover:text-indigo-700">
        ← Back to Events
      </Link>

      {bookingSuccess && (
        <div className="mt-4 rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-sm text-emerald-800">
          <p className="font-semibold">Booking confirmed! Booking #{bookingSuccess.id}</p>
          <p className="mt-1">
            Reserved {bookingSuccess.numberOfTickets} ticket(s) for{' '}
            {formatCurrency(bookingSuccess.totalPrice)}.{' '}
            <Link to="/my-bookings" className="font-semibold underline">
              View My Bookings
            </Link>
          </p>
        </div>
      )}

      <div className="mt-4 rounded-2xl border border-slate-200 bg-white p-6 shadow-xs sm:p-8">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <div className="mb-2 flex items-center gap-2">
              <span className="rounded-md bg-slate-100 px-2 py-0.5 font-mono text-xs font-semibold text-slate-700">
                {event.eventCode}
              </span>
              <span className="rounded-full bg-indigo-50 px-2.5 py-0.5 text-xs font-semibold text-indigo-700">
                {event.category}
              </span>
            </div>
            <h1 className="text-2xl font-bold text-slate-900 sm:text-3xl">{event.name}</h1>
            <p className="mt-1 text-sm text-slate-500">{event.venue}</p>
          </div>
          <span className="rounded-xl bg-indigo-50 px-4 py-2 text-lg font-bold text-indigo-700">
            {formatCurrency(event.ticketPrice)}
          </span>
        </div>

        <div className="mt-8 grid gap-4 rounded-xl bg-slate-50 p-4 sm:grid-cols-3">
          <div>
            <p className="text-xs font-medium uppercase tracking-wide text-slate-500">Date &amp; Time</p>
            <p className="mt-1 text-sm font-semibold text-slate-900">
              {formatDateTime(event.eventDateTime)}
            </p>
          </div>
          <div>
            <p className="text-xs font-medium uppercase tracking-wide text-slate-500">Venue</p>
            <p className="mt-1 text-sm font-semibold text-slate-900">{event.venue}</p>
          </div>
          <div>
            <p className="text-xs font-medium uppercase tracking-wide text-slate-500">Availability</p>
            <p className="mt-1 text-sm font-semibold text-slate-900">
              {event.availableSeats} / {event.totalSeats} seats
            </p>
          </div>
        </div>

        <div className="mt-6 flex items-center justify-end">
          <button
            type="button"
            disabled={soldOut || isPast}
            onClick={handleBookClick}
            className="rounded-lg bg-indigo-600 px-6 py-2.5 text-sm font-semibold text-white transition hover:bg-indigo-700 disabled:cursor-not-allowed disabled:bg-slate-300"
          >
            {isPast
              ? 'Event Ended'
              : soldOut
                ? 'Sold Out'
                : isAuthenticated
                  ? 'Book Tickets'
                  : 'Sign in to Book'}
          </button>
        </div>
      </div>

      {showModal && (
        <BookingModal
          event={event}
          onClose={() => setShowModal(false)}
          onBooked={handleBooked}
        />
      )}
    </div>
  );
}
