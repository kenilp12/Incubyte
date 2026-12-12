import { useState } from 'react';
import { bookingApi } from '../api/bookingApi';
import ErrorBanner from './ErrorBanner';
import { extractApiError, formatCurrency } from '../utils/formatters';

export default function BookingModal({ event, onClose, onBooked }) {
  const maxBookable = Math.min(20, event.availableSeats);
  const [numberOfTickets, setNumberOfTickets] = useState(1);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  const totalPrice = Number(event.ticketPrice) * numberOfTickets;

  const handleConfirm = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const booking = await bookingApi.bookEvent(event.id, Number(numberOfTickets));
      onBooked(booking);
    } catch (err) {
      setError(extractApiError(err, 'Could not complete booking'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
      <div className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl">
        <div className="flex items-start justify-between gap-4">
          <div>
            <h2 className="text-lg font-bold text-slate-900">Book Tickets</h2>
            <p className="mt-0.5 text-sm text-slate-500">
              {event.name} ({event.eventCode})
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="rounded-md px-2 py-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
          >
            ✕
          </button>
        </div>

        <div className="mt-4">
          <ErrorBanner message={error} onDismiss={() => setError('')} />

          <form onSubmit={handleConfirm} className="space-y-4">
            <div>
              <label htmlFor="numberOfTickets" className="block text-sm font-medium text-slate-700">
                Number of tickets (max {maxBookable})
              </label>
              <input
                id="numberOfTickets"
                type="number"
                min={1}
                max={maxBookable}
                required
                value={numberOfTickets}
                onChange={(e) =>
                  setNumberOfTickets(Math.max(1, Math.min(maxBookable, Number(e.target.value) || 1)))
                }
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-100"
              />
            </div>

            <div className="rounded-xl bg-slate-50 p-4 text-sm">
              <div className="flex justify-between text-slate-600">
                <span>Price per ticket</span>
                <span>{formatCurrency(event.ticketPrice)}</span>
              </div>
              <div className="mt-2 flex justify-between border-t border-slate-200 pt-2 font-semibold text-slate-900">
                <span>Total Price</span>
                <span>{formatCurrency(totalPrice)}</span>
              </div>
            </div>

            <div className="flex justify-end gap-3 pt-2">
              <button
                type="button"
                onClick={onClose}
                className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={submitting}
                className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
              >
                {submitting ? 'Booking...' : 'Confirm Booking'}
              </button>
            </div>
          </form>
        </div>
      </div>
    </div>
  );
}
