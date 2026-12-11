import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { bookingApi } from '../api/bookingApi';
import ErrorBanner from '../components/ErrorBanner';
import { extractApiError, formatCurrency, formatDateTime } from '../utils/formatters';

export default function MyBookingsPage() {
  const [bookings, setBookings] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [cancellingId, setCancellingId] = useState(null);

  useEffect(() => {
    bookingApi
      .getMyBookings()
      .then(setBookings)
      .catch((err) => setError(extractApiError(err, 'Failed to fetch bookings')))
      .finally(() => setLoading(false));
  }, []);

  const handleCancel = async (bookingId) => {
    setError('');
    setCancellingId(bookingId);
    try {
      const updated = await bookingApi.cancelBooking(bookingId);
      setBookings((prev) => prev.map((b) => (b.id === bookingId ? updated : b)));
    } catch (err) {
      setError(extractApiError(err, 'Failed to cancel booking'));
    } finally {
      setCancellingId(null);
    }
  };

  if (loading) {
    return <div className="py-16 text-center text-sm text-slate-500">Loading your bookings...</div>;
  }

  return (
    <div className="mx-auto max-w-4xl">
      <div className="mb-6 flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">My Bookings</h1>
          <p className="mt-1 text-sm text-slate-500">View your ticket reservations and cancel if plans change.</p>
        </div>
        <Link
          to="/"
          className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
        >
          Browse Events
        </Link>
      </div>

      <ErrorBanner message={error} onDismiss={() => setError('')} />

      {bookings.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-12 text-center">
          <p className="text-base font-medium text-slate-700">No bookings yet</p>
          <p className="mt-1 text-sm text-slate-500">Find an event and reserve your seats.</p>
          <Link
            to="/"
            className="mt-4 inline-block rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700"
          >
            Explore Events
          </Link>
        </div>
      ) : (
        <div className="space-y-4">
          {bookings.map((booking) => {
            const isConfirmed = booking.status === 'CONFIRMED';
            return (
              <div
                key={booking.id}
                className="flex flex-col justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-5 shadow-xs sm:flex-row sm:items-center"
              >
                <div>
                  <div className="flex flex-wrap items-center gap-2.5">
                    <span className="rounded-md bg-slate-100 px-2 py-0.5 font-mono text-xs font-semibold text-slate-700">
                      {booking.bookingReference}
                    </span>
                    <span
                      className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                        isConfirmed
                          ? 'bg-emerald-50 text-emerald-700'
                          : 'bg-slate-100 text-slate-500'
                      }`}
                    >
                      {booking.status}
                    </span>
                  </div>

                  <h2 className="mt-2 text-lg font-semibold text-slate-900">
                    <Link to={`/events/${booking.eventId}`} className="hover:text-indigo-600">
                      {booking.eventTitle}
                    </Link>
                  </h2>
                  <p className="text-sm text-slate-500">
                    {booking.eventVenue} • {formatDateTime(booking.eventDate)}
                  </p>
                  <p className="mt-2 text-sm text-slate-700">
                    Seats: <span className="font-semibold">{booking.seatsBooked}</span> • Total:{' '}
                    <span className="font-semibold">{formatCurrency(booking.totalAmount)}</span>
                  </p>
                </div>

                {isConfirmed && (
                  <button
                    type="button"
                    disabled={cancellingId === booking.id}
                    onClick={() => handleCancel(booking.id)}
                    className="self-start rounded-lg border border-red-200 px-4 py-2 text-sm font-medium text-red-600 transition hover:bg-red-50 disabled:opacity-60 sm:self-center"
                  >
                    {cancellingId === booking.id ? 'Cancelling...' : 'Cancel Booking'}
                  </button>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
