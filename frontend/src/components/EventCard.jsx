import { Link } from 'react-router-dom';
import { formatCurrency, formatDateTime } from '../utils/formatters';

export default function EventCard({ event }) {
  const soldOut = event.availableSeats <= 0;
  const lowSeats = !soldOut && event.availableSeats <= 10;

  return (
    <article className="flex flex-col justify-between rounded-2xl border border-slate-200 bg-white p-5 shadow-xs transition hover:border-indigo-200 hover:shadow-md">
      <div>
        <div className="flex items-start justify-between gap-3">
          <h2 className="text-lg font-semibold text-slate-900 line-clamp-2">{event.title}</h2>
          <span className="shrink-0 rounded-full bg-indigo-50 px-2.5 py-1 text-xs font-semibold text-indigo-700">
            {formatCurrency(event.price)}
          </span>
        </div>

        <p className="mt-2 text-sm text-slate-600 line-clamp-2">
          {event.description || 'No description provided.'}
        </p>

        <dl className="mt-4 space-y-1.5 text-xs text-slate-500">
          <div className="flex items-center gap-2">
            <dt className="font-medium text-slate-700">Date:</dt>
            <dd>{formatDateTime(event.eventDate)}</dd>
          </div>
          <div className="flex items-center gap-2">
            <dt className="font-medium text-slate-700">Venue:</dt>
            <dd className="truncate">{event.venue}</dd>
          </div>
        </dl>
      </div>

      <div className="mt-5 flex items-center justify-between border-t border-slate-100 pt-4">
        <span
          className={`text-xs font-semibold ${
            soldOut ? 'text-red-600' : lowSeats ? 'text-amber-600' : 'text-emerald-600'
          }`}
        >
          {soldOut
            ? 'Sold out'
            : `${event.availableSeats} / ${event.totalSeats} seats left`}
        </span>

        <Link
          to={`/events/${event.id}`}
          className="rounded-lg bg-indigo-600 px-3.5 py-1.5 text-xs font-semibold text-white transition hover:bg-indigo-700"
        >
          View Details
        </Link>
      </div>
    </article>
  );
}
