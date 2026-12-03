import { createBrowserRouter, Navigate, type RouteObject } from 'react-router'
import { Layout } from './components/Layout.tsx'
import { RequireRole } from './components/RequireRole.tsx'
import { AdminEventsPage } from './pages/AdminEventsPage.tsx'
import { AdminUsersPage } from './pages/AdminUsersPage.tsx'
import { AdminVenuePage } from './pages/AdminVenuePage.tsx'
import { AdminVenuesPage } from './pages/AdminVenuesPage.tsx'
import { BookingPage } from './pages/BookingPage.tsx'
import { BookingsPage } from './pages/BookingsPage.tsx'
import { CheckoutPage } from './pages/CheckoutPage.tsx'
import { EventPage } from './pages/EventPage.tsx'
import { EventsPage } from './pages/EventsPage.tsx'
import { LoginPage } from './pages/LoginPage.tsx'
import { NotFoundPage } from './pages/NotFoundPage.tsx'
import { OrganizerEventPage } from './pages/OrganizerEventPage.tsx'
import { OrganizerPage } from './pages/OrganizerPage.tsx'
import { PerformancePage } from './pages/PerformancePage.tsx'
import { ProfilePage } from './pages/ProfilePage.tsx'
import { RegisterPage } from './pages/RegisterPage.tsx'

/** Маршруты интерфейса (раздел 7, «Экраны»). Защищённые группы проверяют сессию и роль через RequireRole. */
export const routes: RouteObject[] = [
  {
    element: <Layout />,
    children: [
      { index: true, element: <Navigate to="/events" replace /> },
      { path: 'events', element: <EventsPage /> },
      { path: 'events/:id', element: <EventPage /> },
      { path: 'performances/:id', element: <PerformancePage /> },
      { path: 'login', element: <LoginPage /> },
      { path: 'register', element: <RegisterPage /> },
      {
        element: <RequireRole />,
        children: [{ path: 'profile', element: <ProfilePage /> }],
      },
      {
        element: <RequireRole roles={['CUSTOMER']} />,
        children: [
          { path: 'performances/:id/checkout', element: <CheckoutPage /> },
          { path: 'bookings', element: <BookingsPage /> },
          { path: 'bookings/:reference', element: <BookingPage /> },
        ],
      },
      {
        element: <RequireRole roles={['ORGANIZER']} />,
        children: [
          { path: 'organizer', element: <OrganizerPage /> },
          { path: 'organizer/events/:id', element: <OrganizerEventPage /> },
        ],
      },
      {
        element: <RequireRole roles={['ADMIN']} />,
        children: [
          { path: 'admin', element: <Navigate to="/admin/venues" replace /> },
          { path: 'admin/venues', element: <AdminVenuesPage /> },
          { path: 'admin/venues/:id', element: <AdminVenuePage /> },
          { path: 'admin/events', element: <AdminEventsPage /> },
          { path: 'admin/users', element: <AdminUsersPage /> },
        ],
      },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
]

export const router = createBrowserRouter(routes)
