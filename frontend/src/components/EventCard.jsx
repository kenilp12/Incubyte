import { Link } from 'react-router-dom';
import { formatCurrency, formatDateTime } from '../utils/formatters';

export default function EventCard({ event, onBook }) {
  const soldOut = event.availableSeats <= 0;
  const isStarted = new Date(event.eventDateTime) <= new Date();
  const lowSeats = !soldOut && event.availableSeats <= 10;
  const disabled = soldOut || isStarted;

  return (
    <article className="flex flex-col justify-between rounded-2xl border border-slate-200 bg-white p-5 shadow-xs transition hover:border-indigo-200 hover:shadow-md">
      <div>
        <div className="flex items-center justify-between gap-2">
          <span className="rounded-md bg-slate-100 px-2 py-0.5 font-mono text-xs font-semibold text-slate-600">
            {event.eventCode}
          </span>
          <span className="rounded-full bg-indigo-50 px-2.5 py-0.5 text-xs font-semibold text-indigo-700">
            {event.category}
          </span>
        </div>

        <div className="mt-3 flex items-start justify-between gap-3">
          <h2 className="text-lg font-semibold text-slate-900 line-clamp-2">{event.name}</h2>
          <span className="shrink-0 text-sm font-bold text-indigo-700">
            {formatCurrency(event.ticketPrice)}
          </span>
        </div>

        <dl className="mt-4 space-y-1.5 text-xs text-slate-500">
          <div className="flex items-center gap-2">
            <dt className="font-medium text-slate-700">Date:</dt>
            <dd>{formatDateTime(event.eventDateTime)}</dd>
          </div>
          <div className="flex items-center gap-2">
            <dt className="font-medium text-slate-700">Venue:</dt>
            <dd className="truncate">{event.venue}</dd>
          </div>
        </dl>
      </div>

      <div className="mt-5 flex flex-wrap items-center justify-between gap-2 border-t border-slate-100 pt-4">
        <span
          className={`text-xs font-semibold ${
            isStarted
              ? 'text-slate-500'
              : soldOut
                ? 'text-red-600'
                : lowSeats
                  ? 'text-amber-600'
                  : 'text-emerald-600'
          }`}
        >
          {isStarted
            ? 'Event started'
            : soldOut
              ? 'Sold out'
              : `${event.availableSeats} / ${event.totalSeats} seats left`}
        </span>

        <div className="flex items-center gap-2">
          <Link
            to={`/events/${event.id}`}
            className="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 transition hover:bg-slate-50"
          >
            Details
          </Link>
          {onBook && (
            <button
              type="button"
              disabled={disabled}
              onClick={() => onBook(event)}
              className="rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white transition hover:bg-indigo-700 disabled:cursor-not-allowed disabled:bg-slate-300"
            >
              {isStarted ? 'Started' : soldOut ? 'Sold Out' : 'Book'}
            </button>
          )}
        </div>
      </div>
    </article>
  );
}
