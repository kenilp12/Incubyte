import axiosClient from './axiosClient';

export const eventApi = {
  getEvents: ({ search = '', page = 0, size = 9 } = {}) =>
    axiosClient
      .get('/events', {
        params: {
          ...(search.trim() ? { search: search.trim() } : {}),
          page,
          size,
        },
      })
      .then((res) => res.data),

  searchEvents: ({
    name = '',
    venue = '',
    category = '',
    startDate = '',
    endDate = '',
    minPrice = '',
    maxPrice = '',
    page = 0,
    size = 9,
  } = {}) => {
    const params = { page, size };
    if (name.trim()) params.name = name.trim();
    if (venue.trim()) params.venue = venue.trim();
    if (category.trim()) params.category = category.trim();
    if (startDate) params.startDate = `${startDate}T00:00:00`;
    if (endDate) params.endDate = `${endDate}T23:59:59`;
    if (minPrice !== '' && minPrice !== null) params.minPrice = minPrice;
    if (maxPrice !== '' && maxPrice !== null) params.maxPrice = maxPrice;

    return axiosClient.get('/events/search', { params }).then((res) => res.data);
  },

  getEventById: (id) => axiosClient.get(`/events/${id}`).then((res) => res.data),
  createEvent: (payload) => axiosClient.post('/events', payload).then((res) => res.data),
  updateEvent: (id, payload) => axiosClient.put(`/events/${id}`, payload).then((res) => res.data),
  addSeats: (id, seats) => axiosClient.post(`/events/${id}/add-seats`, { seats }).then((res) => res.data),
  deleteEvent: (id) => axiosClient.delete(`/events/${id}`),
};
