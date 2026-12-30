import { lazy, Suspense } from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { PlatformProvider } from './context/PlatformContext';
import { AuthProvider } from './context/AuthContext';
import AppLayout from './layouts/AppLayout';
import ProtectedRoute from './components/ProtectedRoute';
import ErrorBoundary from './components/ErrorBoundary';
import LoadingSkeleton from './components/LoadingSkeleton';

const LandingPage = lazy(() => import('./pages/LandingPage'));
const OnboardingPage = lazy(() => import('./pages/OnboardingPage'));
const CitiesPage = lazy(() => import('./pages/CitiesPage'));
const LoginPage = lazy(() => import('./pages/LoginPage'));
const RegisterPage = lazy(() => import('./pages/RegisterPage'));
const CitizenDashboardPage = lazy(() => import('./pages/CitizenDashboardPage'));
const ReportIssuePage = lazy(() => import('./pages/ReportIssuePage'));
const MyReportsPage = lazy(() => import('./pages/MyReportsPage'));
const NearbyIncidentsPage = lazy(() => import('./pages/NearbyIncidentsPage'));
const IncidentDetailsPage = lazy(() => import('./pages/IncidentDetailsPage'));
const NotificationsPage = lazy(() => import('./pages/NotificationsPage'));
const CitizenFeedbackPage = lazy(() => import('./pages/CitizenFeedbackPage'));
const ProfileSettingsPage = lazy(() => import('./pages/ProfileSettingsPage'));
const SystemHealthPage = lazy(() => import('./pages/SystemHealthPage'));
const TransparencyPage = lazy(() => import('./pages/TransparencyPage'));
const CommunityPartnerPage = lazy(() => import('./pages/CommunityPartnerPage'));
const OrgDashboardPage = lazy(() => import('./pages/OrgDashboardPage'));
const MapPreviewPage = lazy(() => import('./pages/MapPreviewPage'));

const AdminDashboardPage = lazy(() => import('./pages/admin/AdminDashboardPage'));
const AdminPilotOpsPage = lazy(() => import('./pages/admin/AdminPilotOpsPage'));
const PilotEvaluationPage = lazy(() => import('./pages/admin/PilotEvaluationPage'));
const AdminExpansionPage = lazy(() => import('./pages/admin/AdminExpansionPage'));
const AdminGrowthOpsPage = lazy(() => import('./pages/admin/AdminGrowthOpsPage'));
const AdminIncidentsPage = lazy(() => import('./pages/admin/AdminIncidentsPage'));
const AdminIncidentReviewPage = lazy(() => import('./pages/admin/AdminIncidentReviewPage'));
const AdminIntelligencePage = lazy(() => import('./pages/admin/AdminIntelligencePage'));
const AdminImpactCommandPage = lazy(() => import('./pages/admin/AdminImpactCommandPage'));
const AdminHotspotsPage = lazy(() => import('./pages/admin/AdminHotspotsPage'));
const AdminMapPage = lazy(() => import('./pages/admin/AdminMapPage'));
const AdminAnalyticsPage = lazy(() => import('./pages/admin/AdminAnalyticsPage'));
const AdminDataQualityPage = lazy(() => import('./pages/admin/AdminDataQualityPage'));
const AdminModelEvaluationPage = lazy(() => import('./pages/admin/AdminModelEvaluationPage'));
const AdminUsersDepartmentsPage = lazy(() => import('./pages/admin/AdminUsersDepartmentsPage'));
const AdminAuditLogsPage = lazy(() => import('./pages/admin/AdminAuditLogsPage'));

const ALL_AUTHENTICATED = ['CITIZEN', 'REVIEWER', 'CITY_ADMIN', 'PLATFORM_ADMIN'];
const AUTHORITY_ROLES = ['REVIEWER', 'CITY_ADMIN', 'PLATFORM_ADMIN'];
const ADMIN_ROLES = ['CITY_ADMIN', 'PLATFORM_ADMIN'];

export default function App() {
  return (
    <PlatformProvider>
      <AuthProvider>
        <BrowserRouter>
          <ErrorBoundary>
            <Suspense fallback={<LoadingSkeleton cards={3} />}>
              <Routes>
                <Route element={<AppLayout />}>
                  {/* Public Routes */}
                  <Route path="/" element={<LandingPage />} />
                  <Route path="/onboarding" element={<OnboardingPage />} />
                  <Route path="/cities" element={<CitiesPage />} />
                  <Route path="/login" element={<LoginPage />} />
                  <Route path="/register" element={<RegisterPage />} />
                  <Route path="/nearby" element={<NearbyIncidentsPage />} />
                  <Route path="/incidents/:id" element={<IncidentDetailsPage />} />
                  <Route path="/community" element={<CommunityPartnerPage />} />
                  <Route path="/transparency" element={<TransparencyPage />} />
                  <Route path="/system" element={<SystemHealthPage />} />
                  <Route path="/map-preview" element={<MapPreviewPage />} />

                  {/* Citizen Protected Routes */}
                  <Route
                    path="/citizen/dashboard"
                    element={
                      <ProtectedRoute allowedRoles={ALL_AUTHENTICATED}>
                        <CitizenDashboardPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/citizen/report"
                    element={
                      <ProtectedRoute allowedRoles={ALL_AUTHENTICATED}>
                        <ReportIssuePage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/citizen/reports"
                    element={
                      <ProtectedRoute allowedRoles={ALL_AUTHENTICATED}>
                        <MyReportsPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/citizen/notifications"
                    element={
                      <ProtectedRoute allowedRoles={ALL_AUTHENTICATED}>
                        <NotificationsPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/partner/dashboard"
                    element={
                      <ProtectedRoute allowedRoles={ALL_AUTHENTICATED}>
                        <OrgDashboardPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/citizen/feedback"
                    element={
                      <ProtectedRoute allowedRoles={ALL_AUTHENTICATED}>
                        <CitizenFeedbackPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/citizen/profile"
                    element={
                      <ProtectedRoute allowedRoles={ALL_AUTHENTICATED}>
                        <ProfileSettingsPage />
                      </ProtectedRoute>
                    }
                  />

                  {/* Authority & Admin Protected Routes */}
                  <Route
                    path="/admin/dashboard"
                    element={
                      <ProtectedRoute allowedRoles={AUTHORITY_ROLES}>
                        <AdminDashboardPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/admin/pilot"
                    element={
                      <ProtectedRoute allowedRoles={AUTHORITY_ROLES}>
                        <AdminPilotOpsPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/admin/growth"
                    element={
                      <ProtectedRoute allowedRoles={AUTHORITY_ROLES}>
                        <AdminGrowthOpsPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/admin/incidents"
                    element={
                      <ProtectedRoute allowedRoles={AUTHORITY_ROLES}>
                        <AdminIncidentsPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/admin/incidents/:id"
                    element={
                      <ProtectedRoute allowedRoles={AUTHORITY_ROLES}>
                        <AdminIncidentReviewPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/admin/intelligence"
                    element={
                      <ProtectedRoute allowedRoles={AUTHORITY_ROLES}>
                        <AdminIntelligencePage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/admin/impact"
                    element={
                      <ProtectedRoute allowedRoles={AUTHORITY_ROLES}>
                        <AdminImpactCommandPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/admin/hotspots"
                    element={
                      <ProtectedRoute allowedRoles={AUTHORITY_ROLES}>
                        <AdminHotspotsPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/admin/map"
                    element={
                      <ProtectedRoute allowedRoles={AUTHORITY_ROLES}>
                        <AdminMapPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/admin/analytics"
                    element={
                      <ProtectedRoute allowedRoles={AUTHORITY_ROLES}>
                        <AdminAnalyticsPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/admin/data-quality"
                    element={
                      <ProtectedRoute allowedRoles={AUTHORITY_ROLES}>
                        <AdminDataQualityPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/admin/pilot-evaluation"
                    element={
                      <ProtectedRoute allowedRoles={AUTHORITY_ROLES}>
                        <PilotEvaluationPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/admin/expansion"
                    element={
                      <ProtectedRoute allowedRoles={ADMIN_ROLES}>
                        <AdminExpansionPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/admin/model-evaluation"
                    element={
                      <ProtectedRoute allowedRoles={AUTHORITY_ROLES}>
                        <AdminModelEvaluationPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/admin/users"
                    element={
                      <ProtectedRoute allowedRoles={ADMIN_ROLES}>
                        <AdminUsersDepartmentsPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/admin/audit-logs"
                    element={
                      <ProtectedRoute allowedRoles={ADMIN_ROLES}>
                        <AdminAuditLogsPage />
                      </ProtectedRoute>
                    }
                  />
                </Route>

                <Route path="*" element={<Navigate to="/" replace />} />
              </Routes>
            </Suspense>
          </ErrorBoundary>
        </BrowserRouter>
      </AuthProvider>
    </PlatformProvider>
  );
}
