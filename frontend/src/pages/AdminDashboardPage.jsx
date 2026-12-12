import { useEffect, useState } from 'react';
import { bookingApi } from '../api/bookingApi';
import { eventApi } from '../api/eventApi';
import ErrorBanner from '../components/ErrorBanner';
import {
  extractApiError,
  formatCurrency,
  formatDateTime,
  toDateTimeLocalInput,
} from '../utils/formatters';

const EMPTY_FORM = {
  eventCode: '',
  name: '',
  venue: '',
  category: '',
  eventDateTime: '',
  ticketPrice: '499.00',
  totalSeats: 50,
};

export default function AdminDashboardPage() {
  const [activeTab, setActiveTab] = useState('events');
  const [events, setEvents] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const [form, setForm] = useState(EMPTY_FORM);
  const [editingId, setEditingId] = useState(null);
  const [saving, setSaving] = useState(false);

  const [seatsToAdd, setSeatsToAdd] = useState({});
  const [addingSeatsId, setAddingSeatsId] = useState(null);

  const loadData = async () => {
    setLoading(true);
    setError('');
    try {
      const [eventsRes, bookingsRes] = await Promise.all([
        eventApi.getEvents({ page: 0, size: 50 }),
        bookingApi.getAllBookings(),
      ]);
      setEvents(eventsRes.content || []);
      setBookings(bookingsRes || []);
    } catch (err) {
      const msg =
        err?.response?.status === 403
          ? 'Access denied (403): Administrator permissions are required.'
          : extractApiError(err, 'Failed to load admin dashboard data');
      setError(msg);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, []);

  const handleEdit = (event) => {
    setError('');
    setSuccess('');
    setEditingId(event.id);
    setForm({
      eventCode: event.eventCode,
      name: event.name,
      venue: event.venue,
      category: event.category,
      eventDateTime: toDateTimeLocalInput(event.eventDateTime),
      ticketPrice: String(event.ticketPrice),
      totalSeats: event.totalSeats,
    });
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const handleCancelEdit = () => {
    setEditingId(null);
    setForm(EMPTY_FORM);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    setSaving(true);

    const payload = {
      eventCode: form.eventCode,
      name: form.name,
      venue: form.venue,
      category: form.category,
      eventDateTime: form.eventDateTime.length === 16 ? `${form.eventDateTime}:00` : form.eventDateTime,
      ticketPrice: Number(form.ticketPrice),
      totalSeats: Number(form.totalSeats),
    };

    try {
      if (editingId) {
        await eventApi.updateEvent(editingId, payload);
        setSuccess(`Event "${payload.name}" updated.`);
      } else {
        await eventApi.createEvent(payload);
        setSuccess(`Event "${payload.name}" created.`);
      }
      handleCancelEdit();
      await loadData();
    } catch (err) {
      setError(extractApiError(err, 'Could not save event'));
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async (event) => {
    setError('');
    setSuccess('');
    try {
      await eventApi.deleteEvent(event.id);
      setEvents((prev) => prev.filter((item) => item.id !== event.id));
      setSuccess(`Event "${event.name}" deleted.`);
    } catch (err) {
      setError(extractApiError(err, 'Could not delete event'));
    }
  };

  const handleAddSeats = async (e, event) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    const count = Number(seatsToAdd[event.id]);
    if (!Number.isInteger(count) || count < 1) {
      setError('Enter a valid positive number of seats to add.');
      return;
    }

    setAddingSeatsId(event.id);
    try {
      const updated = await eventApi.addSeats(event.id, count);
      setEvents((prev) => prev.map((item) => (item.id === event.id ? updated : item)));
      setSeatsToAdd((prev) => ({ ...prev, [event.id]: '' }));
      setSuccess(`Added ${count} seat(s) to "${updated.name}".`);
    } catch (err) {
      setError(extractApiError(err, 'Could not add seats'));
    } finally {
      setAddingSeatsId(null);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Admin Dashboard</h1>
          <p className="mt-1 text-sm text-slate-500">
            Create events, add seats, adjust capacity, and review ticket bookings.
          </p>
        </div>

        <div className="flex rounded-lg border border-slate-200 bg-white p-1">
          <button
            type="button"
            onClick={() => setActiveTab('events')}
            className={`rounded-md px-4 py-1.5 text-sm font-medium transition ${
              activeTab === 'events' ? 'bg-indigo-600 text-white' : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            Events ({events.length})
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('bookings')}
            className={`rounded-md px-4 py-1.5 text-sm font-medium transition ${
              activeTab === 'bookings' ? 'bg-indigo-600 text-white' : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            All Bookings ({bookings.length})
          </button>
        </div>
      </div>

      {success && (
        <div className="flex items-center justify-between gap-3 rounded-lg border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
          <span>{success}</span>
          <button
            type="button"
            onClick={() => setSuccess('')}
            className="font-semibold text-emerald-700 hover:text-emerald-900"
          >
            ✕
          </button>
        </div>
      )}

      <ErrorBanner message={error} onDismiss={() => setError('')} />

      {activeTab === 'events' ? (
        <div className="grid gap-8 lg:grid-cols-5">
          <form
            onSubmit={handleSubmit}
            className="h-fit rounded-2xl border border-slate-200 bg-white p-6 shadow-xs lg:col-span-2"
          >
            <h2 className="text-lg font-semibold text-slate-900">
              {editingId ? 'Edit Event' : 'Create New Event'}
            </h2>

            <div className="mt-4 space-y-3.5">
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-slate-700">Event Code</label>
                  <input
                    type="text"
                    required
                    value={form.eventCode}
                    onChange={(e) => setForm({ ...form, eventCode: e.target.value })}
                    className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                    placeholder="EVT-2027-01"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700">Category</label>
                  <input
                    type="text"
                    required
                    value={form.category}
                    onChange={(e) => setForm({ ...form, category: e.target.value })}
                    className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                    placeholder="Conference"
                  />
                </div>
              </div>

              <div>
                <label className="block text-xs font-medium text-slate-700">Event Name</label>
                <input
                  type="text"
                  required
                  value={form.name}
                  onChange={(e) => setForm({ ...form, name: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                  placeholder="Software Craftsmanship Meetup"
                />
              </div>

              <div>
                <label className="block text-xs font-medium text-slate-700">Venue</label>
                <input
                  type="text"
                  required
                  value={form.venue}
                  onChange={(e) => setForm({ ...form, venue: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                  placeholder="Pune Tech Hub"
                />
              </div>

              <div>
                <label className="block text-xs font-medium text-slate-700">Event Date &amp; Time</label>
                <input
                  type="datetime-local"
                  required
                  value={form.eventDateTime}
                  onChange={(e) => setForm({ ...form, eventDateTime: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-slate-700">Total Seats</label>
                  <input
                    type="number"
                    min={1}
                    required
                    value={form.totalSeats}
                    onChange={(e) => setForm({ ...form, totalSeats: e.target.value })}
                    className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700">Ticket Price (INR)</label>
                  <input
                    type="number"
                    min="0"
                    step="0.01"
                    required
                    value={form.ticketPrice}
                    onChange={(e) => setForm({ ...form, ticketPrice: e.target.value })}
                    className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                  />
                </div>
              </div>

              <div className="flex gap-2 pt-2">
                <button
                  type="submit"
                  disabled={saving}
                  className="flex-1 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
                >
                  {saving ? 'Saving...' : editingId ? 'Update Event' : 'Create Event'}
                </button>
                {editingId && (
                  <button
                    type="button"
                    onClick={handleCancelEdit}
                    className="rounded-lg border border-slate-300 px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
                  >
                    Cancel
                  </button>
                )}
              </div>
            </div>
          </form>

          <div className="space-y-3 lg:col-span-3">
            {loading ? (
              <div className="rounded-2xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
                Loading events...
              </div>
            ) : events.length === 0 ? (
              <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-slate-500">
                No events created yet.
              </div>
            ) : (
              events.map((event) => (
                <div
                  key={event.id}
                  className="space-y-3 rounded-2xl border border-slate-200 bg-white p-5 shadow-xs"
                >
                  <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
                    <div>
                      <div className="flex items-center gap-2">
                        <span className="font-mono text-xs font-semibold text-slate-500">
                          {event.eventCode}
                        </span>
                        <span className="rounded-full bg-indigo-50 px-2 py-0.5 text-xs font-medium text-indigo-700">
                          {event.category}
                        </span>
                      </div>
                      <h3 className="mt-1 font-semibold text-slate-900">{event.name}</h3>
                      <p className="text-xs text-slate-500">
                        {event.venue} • {formatDateTime(event.eventDateTime)}
                      </p>
                      <p className="mt-1.5 text-xs font-medium text-slate-700">
                        Seats: {event.availableSeats} / {event.totalSeats} • Price:{' '}
                        {formatCurrency(event.ticketPrice)}
                      </p>
                    </div>

                    <div className="flex gap-2">
                      <button
                        type="button"
                        onClick={() => handleEdit(event)}
                        className="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50"
                      >
                        Edit
                      </button>
                      <button
                        type="button"
                        onClick={() => handleDelete(event)}
                        className="rounded-lg border border-red-200 px-3 py-1.5 text-xs font-medium text-red-600 hover:bg-red-50"
                      >
                        Delete
                      </button>
                    </div>
                  </div>

                  <form
                    onSubmit={(e) => handleAddSeats(e, event)}
                    className="flex flex-wrap items-center gap-2 border-t border-slate-100 pt-3"
                  >
                    <input
                      type="number"
                      min={1}
                      required
                      value={seatsToAdd[event.id] ?? ''}
                      onChange={(e) =>
                        setSeatsToAdd((prev) => ({ ...prev, [event.id]: e.target.value }))
                      }
                      placeholder="Seats to add"
                      className="w-32 rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs focus:border-indigo-500 focus:outline-none"
                    />
                    <button
                      type="submit"
                      disabled={addingSeatsId === event.id}
                      className="rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-semibold text-white hover:bg-slate-800 disabled:opacity-60"
                    >
                      {addingSeatsId === event.id ? 'Adding...' : '+ Add Seats'}
                    </button>
                  </form>
                </div>
              ))
            )}
          </div>
        </div>
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-xs">
          <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase tracking-wide text-slate-500">
              <tr>
                <th className="px-4 py-3">Booking</th>
                <th className="px-4 py-3">Event</th>
                <th className="px-4 py-3">Attendee</th>
                <th className="px-4 py-3">Tickets</th>
                <th className="px-4 py-3">Total Price</th>
                <th className="px-4 py-3">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {bookings.map((booking) => (
                <tr key={booking.id}>
                  <td className="px-4 py-3 font-mono text-xs font-semibold text-slate-700">
                    #{booking.id} ({booking.eventCode})
                  </td>
                  <td className="px-4 py-3 font-medium text-slate-900">{booking.eventName}</td>
                  <td className="px-4 py-3 text-slate-600">
                    {booking.userName} ({booking.userEmail})
                  </td>
                  <td className="px-4 py-3 text-slate-700">{booking.numberOfTickets}</td>
                  <td className="px-4 py-3 font-medium text-slate-900">
                    {formatCurrency(booking.totalPrice)}
                  </td>
                  <td className="px-4 py-3">
                    <span
                      className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                        booking.status === 'CONFIRMED'
                          ? 'bg-emerald-50 text-emerald-700'
                          : 'bg-slate-100 text-slate-500'
                      }`}
                    >
                      {booking.status}
                    </span>
                  </td>
                </tr>
              ))}
              {bookings.length === 0 && (
                <tr>
                  <td colSpan={6} className="px-4 py-8 text-center text-slate-500">
                    No bookings recorded yet.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
