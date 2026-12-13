export const CURRENCIES = ['INR', 'USD', 'EUR', 'GBP', 'AED', 'SGD', 'THB', 'NPR', 'LKR', 'JPY', 'AUD'];

export const TRAVEL_STYLES = [
  { value: 'BALANCED', label: 'Balanced' },
  { value: 'BUDGET', label: 'Budget' },
  { value: 'BACKPACKER', label: 'Backpacker' },
  { value: 'LUXURY', label: 'Luxury' },
  { value: 'ADVENTURE', label: 'Adventure' },
  { value: 'FAMILY', label: 'Family' },
  { value: 'RELAXED', label: 'Relaxed' },
];

/** Activity / interest categories (match the backend ActivityCategory enum). */
export const ACTIVITY_CATEGORIES = [
  'SIGHTSEEING', 'ADVENTURE', 'NATURE', 'BEACHES', 'HERITAGE', 'TEMPLES', 'FOOD',
  'SHOPPING', 'FAMILY', 'WILDLIFE', 'MUSEUMS', 'CULTURAL', 'RELAXATION',
];
export const INTERESTS = ACTIVITY_CATEGORIES;

/** Destination categories used in the India catalogue. */
export const DESTINATION_CATEGORIES = [
  'Hill Station', 'Beach', 'Heritage', 'Pilgrimage', 'Spiritual', 'Wildlife', 'Nature', 'Waterfall', 'Lake',
  'Backwaters', 'Desert', 'Island', 'Adventure', 'City', 'Cultural',
];

export const EXPENSE_CATEGORIES = [
  'ACCOMMODATION', 'TRANSPORT', 'FOOD', 'ACTIVITIES', 'SHOPPING', 'LOCAL_TRANSPORT', 'MISCELLANEOUS',
];

/** Brand palette for charts: navy, teal, gold, forest, terracotta, sand, slate. */
export const CATEGORY_COLORS = {
  ACCOMMODATION: '#0e1a2b', TRANSPORT: '#4e8b8a', FOOD: '#c29b4a', ACTIVITIES: '#1f4d3a',
  SHOPPING: '#b65a3c', LOCAL_TRANSPORT: '#8fb3b2', MISCELLANEOUS: '#9a8f7d',
};
export const CHART_COLORS = ['#0e1a2b', '#4e8b8a', '#c29b4a', '#1f4d3a', '#b65a3c', '#8fb3b2', '#d9c4a0', '#6b7a90', '#3d7473'];

export const TRIP_STATUSES = ['PLANNING', 'UPCOMING', 'ONGOING', 'COMPLETED', 'CANCELLED'];
export const BOOKING_STATUSES = ['PLANNED', 'CONFIRMED', 'CANCELLED', 'COMPLETED'];
export const BOOKING_TYPES = ['HOTEL', 'TRAIN', 'FLIGHT', 'BUS', 'CAB', 'RENTAL', 'ACTIVITY', 'OTHER'];

export const STATUS_BADGE = {
  PLANNING: 'badge-gold', UPCOMING: 'badge-teal', ONGOING: 'badge-forest', COMPLETED: 'badge-navy', CANCELLED: 'badge-terra',
  PLANNED: 'badge-gold', CONFIRMED: 'badge-forest', PENDING: 'badge-gold', VISIBLE: 'badge-forest', HIDDEN: 'badge-terra',
  ACCEPTED: 'badge-forest', REJECTED: 'badge-terra', OWNER: 'badge-gold', MEMBER: 'badge-teal', VIEWER: '',
  DEMO: 'badge-gold', MANUAL: 'badge-teal',
};

export const PROPERTY_TYPES = ['HOTEL', 'RESORT', 'HERITAGE', 'HOMESTAY', 'HOSTEL', 'GUEST_HOUSE'];
export const PRICE_TIERS = ['BUDGET', 'MID_RANGE', 'PREMIUM', 'LUXURY'];
export const TRANSPORT_TYPES = ['TRAIN', 'FLIGHT', 'BUS', 'LOCAL', 'RENTAL'];

export const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

/** Wikipedia page titles used for real photographs of famous places (loaded at runtime with credit). */
export const SHOWCASE = [
  { title: 'Taj Mahal', caption: 'Taj Mahal, Agra', slug: 'agra' },
  { title: 'Hampi', caption: 'Hampi, Karnataka', slug: 'hampi' },
  { title: 'Munnar', caption: 'Munnar, Kerala', slug: 'munnar' },
  { title: 'Pangong Tso', caption: 'Pangong Lake, Ladakh', slug: 'pangong-lake' },
  { title: 'Charminar', caption: 'Charminar, Hyderabad', slug: 'hyderabad' },
  { title: 'Jaisalmer Fort', caption: 'Jaisalmer, Rajasthan', slug: 'jaisalmer' },
];
