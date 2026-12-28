import { render, screen, fireEvent } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import AIAnalysisPanel from '../components/AIAnalysisPanel';
import IncidentCard from '../components/IncidentCard';
import ReportUpload from '../components/ReportUpload';
import ProtectedRoute from '../components/ProtectedRoute';
import LandingPage from '../pages/LandingPage';
import OnboardingPage from '../pages/OnboardingPage';
import RegisterPage from '../pages/RegisterPage';
import TransparencyPage from '../pages/TransparencyPage';
import CitizenFeedbackPage from '../pages/CitizenFeedbackPage';
import CommunityPartnerPage from '../pages/CommunityPartnerPage';
import AdminPilotOpsPage from '../pages/admin/AdminPilotOpsPage';
import AdminGrowthOpsPage from '../pages/admin/AdminGrowthOpsPage';
import AdminDataQualityPage from '../pages/admin/AdminDataQualityPage';
import AdminModelEvaluationPage from '../pages/admin/AdminModelEvaluationPage';
import AdminIntelligencePage from '../pages/admin/AdminIntelligencePage';
import PilotEvaluationPage from '../pages/admin/PilotEvaluationPage';
import CitiesPage from '../pages/CitiesPage';
import AdminExpansionPage from '../pages/admin/AdminExpansionPage';
import AdminIncidentsPage from '../pages/admin/AdminIncidentsPage';
import AppLayout from '../layouts/AppLayout';
import { PlatformProvider } from '../context/PlatformContext';
import * as AuthContextModule from '../context/AuthContext';
import { LANGUAGE_OPTIONS, translations } from '../i18n/translations';
import { formatLocalizedDate, formatLocalizedNumber } from '../utils/formatters';

vi.mock('../services/api', () => ({
  fetchSystemHealth: vi.fn().mockResolvedValue({ status: 'UP', application: 'GroundTruth AI' }),
  fetchPlatformConfig: vi.fn().mockResolvedValue({
    data: {
      tagline: 'From Citizen Voices to Verified Ground Reality.',
      defaultCity: { cityId: 'hyd-in', name: 'Hyderabad', center: { lat: 17.385, lng: 78.4867 } },
      categories: [{ code: 'POTHOLE_ROAD', label: 'Potholes & Damaged Roads' }],
    },
  }),
  default: { get: vi.fn(), post: vi.fn(), patch: vi.fn() },
}));

vi.mock('../services/publicService', () => ({
  fetchCities: vi.fn().mockResolvedValue([
    {
      cityId: 'hyd-in',
      name: 'Hyderabad',
      state: 'Telangana',
      incidentPrefix: 'HYD',
      active: true,
      pilotActive: true,
      supportedLanguages: ['en', 'te', 'hi'],
      enabledCategories: ['POTHOLE_ROAD', 'GARBAGE'],
      center: { coordinates: [78.4867, 17.385] },
    },
    {
      cityId: 'blr-in',
      name: 'Bengaluru',
      state: 'Karnataka',
      incidentPrefix: 'BLR',
      active: true,
      pilotActive: false,
      supportedLanguages: ['en', 'kn', 'hi'],
      enabledCategories: ['POTHOLE_ROAD'],
      center: { coordinates: [77.5946, 12.9716] },
    },
  ]),
  fetchCityStats: vi.fn().mockResolvedValue({
    cityId: 'hyd-in',
    cityName: 'Hyderabad',
    retentionDays: 365,
    totalIncidents: 12,
    verifiedIncidents: 8,
    resolvedIncidents: 5,
    officialMunicipalIntegrationActive: false,
    disclaimer: 'GroundTruth AI is an independent citizen civic intelligence platform.',
    statusDefinitions: {
      SUBMITTED: 'Initial report received and awaiting reviewer triage.',
    },
  }),
  fetchIntegrationStatus: vi.fn().mockResolvedValue({
    systemName: 'none (no authorized municipal integration configured)',
    authorized: false,
    disclaimer: 'No official municipal API integration is claimed or active unless explicitly authorized and configured.',
  }),
  fetchMyPrivacyRequests: vi.fn().mockResolvedValue([]),
  submitPrivacyRequest: vi.fn().mockResolvedValue({ id: 'priv-1', requestType: 'CORRECTION', status: 'OPEN' }),
  fetchIncidentFeedback: vi.fn().mockResolvedValue({ count: 0, averageRating: 0, items: [] }),
  submitIncidentFeedback: vi.fn().mockResolvedValue({}),
  searchLocationGeocode: vi.fn().mockResolvedValue({ results: [] }),
}));

vi.mock('../services/pilotService', () => ({
  fetchMyFeedback: vi.fn().mockResolvedValue({ data: [] }),
  submitStructuredFeedback: vi.fn().mockResolvedValue({
    data: { id: 'fb-9', feedbackType: 'INCORRECT_AI', adminStatus: 'OPEN', comment: 'Wrong category' },
  }),
  fetchPilots: vi.fn().mockResolvedValue({ data: [] }),
  fetchReportQualityMetrics: vi.fn().mockResolvedValue({
    data: {
      validReportPercentage: 'NOT ENOUGH DATA',
      incompleteSubmissions: 0,
      duplicateSuggestionAccuracy: 'NOT ENOUGH DATA',
      aiClassificationCorrectionRate: 'NOT ENOUGH DATA',
      reviewerRejectionRate: 'NOT ENOUGH DATA',
      evidenceQualityPercentage: 'NOT ENOUGH DATA',
      locationAccuracyPercentage: 'NOT ENOUGH DATA',
      spamOrRejectedCount: 0,
    },
  }),
  fetchReviewerAnalytics: vi.fn().mockResolvedValue({
    data: {
      fairnessNotice: 'Operational metrics measure workload distribution and case complexity.',
      reviewers: [],
    },
  }),
  fetchAdminFeedback: vi.fn().mockResolvedValue({ data: [] }),
  fetchImprovements: vi.fn().mockResolvedValue({ data: [] }),
  fetchMonitoringSnapshot: vi.fn().mockResolvedValue({
    data: { databaseStatus: 'NOT_CONFIGURED', alerts: [], metrics: {} },
  }),
  fetchPilotEvaluationSummary: vi.fn().mockResolvedValue({
    data: {
      cityId: 'hyd-in',
      reportingPeriod: { fromDate: 'ALL_TIME', toDate: 'PRESENT' },
      independenceDisclaimer:
        'GroundTruth AI evaluates platform evidence, AI advisory runs, and human reviewer workflow only. No GHMC or external municipal integration is claimed.',
      pilotOverview: {
        totalReportsSubmitted: 0,
        reportsAwaitingReview: 0,
        reportsReviewed: 0,
        potentialDuplicateSuggestions: 0,
        humanConfirmedDuplicates: 0,
        reportsByCategory: [],
        reportsByWard: [],
        verifiedWardsConfigured: 0,
        wardStatusNote: 'No verified ward dataset configured yet; unverified ward labels are intentionally withheld.',
        averageHoursToFirstReview: 'NOT ENOUGH DATA',
        evidenceBackedResolutionRate: 'NOT ENOUGH DATA',
        evidenceBackedResolvedCount: 0,
        resolvedIncidentsWithoutProofCount: 0,
      },
      reportQuality: {
        sampleSizeReports: 0,
        sampleSizeIncidents: 0,
        validCivicReportPercentage: 'NOT ENOUGH DATA',
        incompleteReportPercentage: 'NOT ENOUGH DATA',
        incorrectCategorySuggestionsCount: 0,
        missingOrUnusableEvidenceCount: 0,
        locationAccuracyPercentage: 'NOT ENOUGH DATA',
        incorrectLocationFeedbackCount: 0,
        reviewerCorrectionRate: 'NOT ENOUGH DATA',
        duplicateSuggestionAccuracyPercentage: 'NOT ENOUGH DATA',
      },
      aiEvaluation: {
        totalAnalyses: 0,
        completedAnalyses: 0,
        uncertainAnalyses: 0,
        averageModelConfidence: 'NOT ENOUGH DATA',
        confidenceDisclaimer: 'AI confidence scores reflect uncalibrated model output and are NEVER equivalent to verified accuracy.',
        humanLabelledSampleSize: 0,
        minimumRequiredSampleSize: 5,
        sampleLimitationNote: 'NOT ENOUGH DATA: Requires at least 5 human-labelled AI pairs.',
        citizenReportedAiErrors: 0,
        classificationMetricsByCategory: [],
      },
      evidenceFusionEvaluation: {
        totalSuggestionsEvaluated: 0,
        humanConfirmedDuplicatesTruePositives: 0,
        falsePositiveSuggestions: 0,
        falsePositiveRatePercentage: 'NOT ENOUGH DATA',
        falseNegativeDuplicateFlags: 0,
        reversedMergesCount: 0,
        autoMergeEnabled: false,
        signalsUsed: { imageSimilarityProvider: 'none' },
      },
      reviewerOperations: {
        totalPendingQueue: 0,
        averageHoursToFirstReview: 'NOT ENOUGH DATA',
        averageReviewCompletionHours: 'NOT ENOUGH DATA',
        reviewerCorrectionRate: 'NOT ENOUGH DATA',
        reopenedIncidentsCount: 0,
        evidenceBackedStatusUpdatesCount: 0,
        fairnessNotice: 'Queue metrics monitor operational capacity and case complexity. Individual reviewers are never ranked publicly.',
      },
      civicImpact: {
        reportsAcknowledged: 0,
        incidentsIndependentlyConfirmed: 0,
        incidentsWithDocumentedResolutionEvidence: 0,
        resolvedWithoutProofCount: 0,
        incidentsAwaitingExternalAuthorityAction: 0,
        averageCitizenSatisfactionRating: 'NOT ENOUGH DATA',
        satisfactionRatingSampleSize: 0,
        moderatedFeedbackCount: 0,
        totalCitizenFeedbackCount: 0,
        impactDisclaimer: 'Verified incidents reflect independent GroundTruth AI human review.',
      },
      dataHygiene: {
        cleanReportsCounted: 0,
        canonicalIncidentsCounted: 0,
        excludedMergedShadowIncidents: 0,
        excludedInvalidOrAnonymizedReports: 0,
        piiExcluded: true,
      },
      metricDefinitions: {
        validCivicReportPercentage: '(Canonical non-rejected incidents / Total canonical incidents) * 100.',
      },
    },
  }),
  exportPilotEvaluationSummary: vi.fn().mockResolvedValue({ data: { piiStripped: true } }),
  reportMapTileFailure: vi.fn(),
  deleteOwnAccount: vi.fn(),
}));

vi.mock('../services/adminService', () => ({
  fetchAiAnalytics: vi.fn().mockResolvedValue({
    data: { summary: { totalAnalyses: 0, averageConfidence: 0 }, duplicates: {}, byCategory: [], byStatus: [] },
  }),
  fetchCityWards: vi.fn().mockResolvedValue({ data: [] }),
  bulkUpdateIncidents: vi.fn().mockResolvedValue({ data: { processedCount: 1 } }),
  fetchExpansionReadiness: vi.fn().mockResolvedValue({
    data: {
      scope: 'GLOBAL_INDIA',
      totalConfiguredCities: 2,
      pilotActiveCitiesCount: 1,
      readyForPilotCitiesCount: 0,
      notReadyCitiesCount: 1,
      datasetDisclaimer: 'Ward boundaries, city readiness, and local contacts rely strictly on verified admin-provided configuration.',
      cities: [
        {
          cityId: 'hyd-in',
          name: 'Hyderabad',
          state: 'Telangana',
          incidentPrefix: 'HYD',
          active: true,
          pilotActive: true,
          readinessStatus: 'PILOT_ACTIVE',
          supportedLanguages: ['en', 'te', 'hi'],
          boundarySource: 'NOT_PROVIDED',
          hasVerifiedGeoBoundary: false,
          prerequisites: { verifiedWardsCount: 0, departmentsCount: 0, reviewersCount: 0, cityAdminsCount: 0 },
          missingPrerequisites: ['Verified ward dataset or boundary source'],
        },
      ],
      scalabilityAssessment: {
        architectureStyle: 'Modular Monolith (Java 21 Spring Boot + Supabase PostgreSQL)',
        microservicesRationale: 'Avoids distributed latency until load metrics justify service extraction.',
        publicCachingEnabled: true,
        cachedRegions: ['cities', 'cityWards', 'publicCityStats'],
        geoSpatialIndexing: 'PostgreSQL bounding-box B-tree index + Haversine spatial queries with GeoJSON [longitude, latitude]',
        maxPageSize: 100,
        asyncAiProcessingEnabled: true,
        storageProvider: 'placeholder',
      },
    },
  }),
  onboardCity: vi.fn().mockResolvedValue({}),
  updateCityConfig: vi.fn().mockResolvedValue({}),
  updateCityStatus: vi.fn().mockResolvedValue({}),
}));

vi.mock('../services/incidentService', () => ({
  fetchIncidents: vi.fn().mockResolvedValue({
    data: {
      content: [{ id: 'inc-9', incidentCode: 'HYD-INC-9', title: 'Blocked drain', status: 'SUBMITTED', priority: 'HIGH' }],
      totalPages: 1,
      totalElements: 1,
    },
  }),
}));

vi.mock('../services/growthService', () => ({
  fetchApprovedPartners: vi.fn().mockResolvedValue({ data: [] }),
  fetchMyPartners: vi.fn().mockResolvedValue({ data: [] }),
  fetchMyVolunteerProfile: vi.fn().mockResolvedValue({ data: null }),
  fetchVolunteerTasks: vi.fn().mockResolvedValue({ data: [] }),
  fetchPublicRoadmap: vi.fn().mockResolvedValue({ data: [] }),
  fetchAdminPartners: vi.fn().mockResolvedValue({ data: [] }),
  fetchAdminVolunteers: vi.fn().mockResolvedValue({ data: [] }),
  fetchFlaggedComments: vi.fn().mockResolvedValue({ data: [] }),
  fetchGrowthAnalytics: vi.fn().mockResolvedValue({
    data: {
      privacyNotice: 'Aggregated operational metrics only.',
      activeCitizens: 0,
      newRegistrationsLast30Days: 0,
      returningUsers: 0,
      reportSubmissionCompletionRate: 'NOT ENOUGH DATA',
      reportQualityPercentage: 'NOT ENOUGH DATA',
      aiCorrectionRate: 'NOT ENOUGH DATA',
      duplicateAcceptanceRate: 'NOT ENOUGH DATA',
      activeReviewersCount: 0,
    },
  }),
  fetchSubscriptionPlans: vi.fn().mockResolvedValue({
    data: {
      paymentConfigured: false,
      citizenReportingPolicy: 'Core citizen civic reporting is permanently free.',
      plans: [{ tier: 'COMMUNITY', monthlyApiQuota: 500, features: 'Free reporting' }],
    },
  }),
  fetchDeveloperKeys: vi.fn().mockResolvedValue({ data: [] }),
  fetchWebhooks: vi.fn().mockResolvedValue({ data: [] }),
  fetchAdminRoadmap: vi.fn().mockResolvedValue({ data: [] }),
}));

vi.mock('../services/intelligenceService', () => ({
  fetchIntelligenceOverview: vi.fn().mockResolvedValue({
    data: {
      unresolvedIncidentsCount: 0,
      recurringZonesCount: 0,
      emergingSignals: [],
      unresolvedTrends: [],
      verificationTrends: [],
      resolutionTrends: { evidenceBackedResolved: 0 },
    },
  }),
  fetchAdminHotspots: vi.fn().mockResolvedValue({ data: { heatmapCells: [], wardDistribution: {} } }),
  fetchPredictiveAnalytics: vi.fn().mockResolvedValue({
    data: {
      predictionStatus: 'Insufficient data for reliable prediction.',
      message: 'Insufficient data for reliable prediction.',
      causalDisclaimer: 'Forecasts reflect statistical baselines only.',
      limitations: [],
    },
  }),
  fetchModelEvaluation: vi.fn().mockResolvedValue({
    data: {
      totalAnalyses: 0,
      reviewerAgreementPercentage: 'INSUFFICIENT DATA',
      reviewerOverridePercentage: 'INSUFFICIENT DATA',
      duplicateAcceptancePercentage: 'INSUFFICIENT DATA',
      averageConfidence: 'INSUFFICIENT DATA',
      averageLatencyMs: 'INSUFFICIENT DATA',
      uncertainAnalyses: 0,
      estimatedTotalCostUsd: 0,
      dataDriftIndicator: 'INSUFFICIENT DATA',
      confidenceDistribution: { low: 0, medium: 0, high: 0 },
      byCategory: [],
    },
  }),
  fetchModelVersionStatus: vi.fn().mockResolvedValue({
    data: {
      provider: 'placeholder',
      activeModelVersion: 'gemini-2.5-flash',
      availableRollbackModels: ['gemini-2.5-flash', 'placeholder'],
    },
  }),
  updateModelVersion: vi.fn().mockResolvedValue({ data: { activeModelVersion: 'placeholder' } }),
  fetchReviewerDecisionSupport: vi.fn().mockResolvedValue({ data: null }),
  fetchCityComparison: vi.fn().mockResolvedValue({
    data: {
      scope: 'GLOBAL_AGGREGATED',
      note: 'Each city is evaluated strictly on its own dataset.',
      cities: [{ cityId: 'hyd-in', cityName: 'Hyderabad', reportCount: 0, canonicalIncidents: 0, unresolvedIncidents: 0, forecastStatus: 'Insufficient data for reliable prediction.' }],
    },
  }),
  exportIntelligenceBundle: vi.fn().mockResolvedValue({ data: {} }),
}));

describe('GroundTruth AI Frontend Workflows', () => {
  it('renders LandingPage branding and primary CTAs', () => {
    render(
      <PlatformProvider>
        <MemoryRouter>
          <LandingPage />
        </MemoryRouter>
      </PlatformProvider>
    );
    expect(screen.getByText(/India Multi-City Civic Intelligence/i)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Report an Issue/i })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Explore Live Map/i })).toBeInTheDocument();
  });

  it('renders OnboardingPage privacy notice, GPS fallback, and tutorials', () => {
    render(
      <PlatformProvider>
        <MemoryRouter>
          <OnboardingPage />
        </MemoryRouter>
      </PlatformProvider>
    );
    expect(screen.getByText(/Hyderabad Pilot Onboarding Guide/i)).toBeInTheDocument();
    expect(screen.getByText(/Location Permission & Manual Pin/i)).toBeInTheDocument();
    expect(screen.getByText(/Tutorial 1: Submitting Your First Report/i)).toBeInTheDocument();
    expect(screen.getByText(/Tutorial 2: Tracking & Adding Evidence/i)).toBeInTheDocument();
  });

  it('enforces privacy consent checkbox on RegisterPage', () => {
    vi.spyOn(AuthContextModule, 'useAuth').mockReturnValue({
      register: vi.fn(),
    });
    render(
      <PlatformProvider>
        <MemoryRouter>
          <RegisterPage />
        </MemoryRouter>
      </PlatformProvider>
    );
    fireEvent.change(screen.getByPlaceholderText('Ananya Rao'), { target: { value: 'Ananya Rao' } });
    fireEvent.change(screen.getByPlaceholderText('ananya@example.com'), { target: { value: 'ananya@example.com' } });
    fireEvent.change(screen.getByPlaceholderText('Min. 8 chars (letters + numbers)'), { target: { value: 'Password123!' } });
    fireEvent.change(screen.getByPlaceholderText('Repeat password'), { target: { value: 'Password123!' } });
    fireEvent.click(screen.getByRole('button', { name: /Create Citizen Account/i }));

    expect(screen.getByText(/accept the privacy & pilot notice/i)).toBeInTheDocument();
  });

  it('blocks unauthorized roles in ProtectedRoute and allows matching roles', () => {
    vi.spyOn(AuthContextModule, 'useAuth').mockReturnValue({
      isAuthenticated: true,
      authLoading: false,
      user: { role: 'CITIZEN', fullName: 'Citizen User' },
    });

    render(
      <MemoryRouter initialEntries={['/admin/users']}>
        <Routes>
          <Route
            path="/admin/users"
            element={
              <ProtectedRoute allowedRoles={['CITY_ADMIN', 'PLATFORM_ADMIN']}>
                <div>Admin Secret</div>
              </ProtectedRoute>
            }
          />
        </Routes>
      </MemoryRouter>
    );

    expect(screen.getByText(/Restricted Workspace/i)).toBeInTheDocument();
    expect(screen.queryByText('Admin Secret')).not.toBeInTheDocument();
  });

  it('displays AI analysis, priority explanation, duplicate actions, and retry on unavailable', () => {
    const onAccept = vi.fn();
    const onReject = vi.fn();
    const onRetry = vi.fn();

    const { rerender } = render(
      <AIAnalysisPanel
        analysis={{
          status: 'COMPLETED',
          isCivicIssue: true,
          category: 'ROAD_DAMAGE',
          severity: 'HIGH',
          confidence: 0.91,
          description: 'Deep pothole in asphalt lane.',
          visibleEvidence: ['Broken asphalt edge'],
          uncertainties: [],
          suggestedActions: ['Dispatch road maintenance'],
        }}
        priorityBreakdown={{
          score: 76.5,
          recommendedPriority: 'HIGH',
          explanation: 'Weighted score 76.5/100',
          disclaimer: 'Internal recommendation only — not an official government priority.',
        }}
        duplicates={[
          {
            id: 'sug-1',
            candidateIncidentCode: 'HYD-INC-2',
            similarityScore: 0.84,
            distanceMeters: 42,
            matchingCategory: true,
            status: 'PENDING',
            similarityReasons: ['Located 42m apart'],
            originalReportReferences: ['HYD-RPT-1', 'HYD-RPT-2'],
          },
        ]}
        onAcceptDuplicate={onAccept}
        onRejectDuplicate={onReject}
      />
    );

    expect(screen.getByText('ROAD_DAMAGE')).toBeInTheDocument();
    expect(screen.getByText('91%')).toBeInTheDocument();
    expect(screen.getByText(/76.5 \/ 100/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Accept & Merge/i }));
    expect(onAccept).toHaveBeenCalledTimes(1);

    rerender(
      <AIAnalysisPanel
        analysis={{ status: 'UNAVAILABLE', errorMessage: 'Provider timeout' }}
        onRetryAnalyze={onRetry}
      />
    );
    expect(screen.getByText(/AI Analysis Unavailable/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Retry Analysis/i }));
    expect(onRetry).toHaveBeenCalledTimes(1);
  });

  it('supports all 8 Indian languages with localized numbers and dates', () => {
    expect(LANGUAGE_OPTIONS).toHaveLength(8);
    ['en', 'te', 'hi', 'ta', 'kn', 'mr', 'bn', 'ml'].forEach((code) => {
      expect(translations[code]).toBeDefined();
      expect(translations[code].tagline).toBeTruthy();
      expect(translations[code].categories.POTHOLE_ROAD).toBeTruthy();
    });
    expect(formatLocalizedNumber(1250, 'en')).toBe('1,250');
    expect(formatLocalizedDate('2026-01-15T10:30:00Z', 'en')).toBeTruthy();
  });

  it('renders TransparencyPage with public stats, integration disclaimer, and privacy policy', async () => {
    vi.spyOn(AuthContextModule, 'useAuth').mockReturnValue({
      isAuthenticated: false,
      user: null,
    });
    render(
      <PlatformProvider>
        <MemoryRouter>
          <TransparencyPage />
        </MemoryRouter>
      </PlatformProvider>
    );
    expect(await screen.findByText(/Public Transparency & Citizen Trust/i)).toBeInTheDocument();
    expect(screen.getByText(/Platform Independence & Integration Status/i)).toBeInTheDocument();
    expect(screen.getByText(/365 days/i)).toBeInTheDocument();
    expect(screen.getByText(/Draft Terms of Use & Reporting Guidelines/i)).toBeInTheDocument();
    expect(screen.getByText(/Urgent Issues & Official Municipal Channels/i)).toBeInTheDocument();
    expect(screen.getByText(/AI Limitations & Mandatory Human Review/i)).toBeInTheDocument();
  });

  it('renders CitizenFeedbackPage and AdminPilotOpsPage workflows', async () => {
    vi.spyOn(AuthContextModule, 'useAuth').mockReturnValue({
      isAuthenticated: true,
      user: { id: 'u-1', role: 'CITY_ADMIN', cityId: 'hyd-in' },
    });

    render(
      <PlatformProvider>
        <MemoryRouter>
          <CitizenFeedbackPage />
        </MemoryRouter>
      </PlatformProvider>
    );
    expect(screen.getByText(/Pilot Feedback & Issue Reporting/i)).toBeInTheDocument();
    expect(screen.getByRole('option', { name: /Report Incorrect AI Classification/i })).toBeInTheDocument();
    expect(screen.getByRole('option', { name: /Status Update Feedback/i })).toBeInTheDocument();
    expect(screen.getByRole('option', { name: /Platform Usability Feedback/i })).toBeInTheDocument();

    render(
      <PlatformProvider>
        <MemoryRouter>
          <AdminPilotOpsPage />
        </MemoryRouter>
      </PlatformProvider>
    );
    expect(await screen.findByText(/Pilot Execution & Operations/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Reviewer Workload/i }));
    expect(screen.getByText(/Operational metrics measure workload distribution/i)).toBeInTheDocument();
  });

  it('renders CommunityPartnerPage and AdminGrowthOpsPage without unapproved partnerships', async () => {
    vi.spyOn(AuthContextModule, 'useAuth').mockReturnValue({
      isAuthenticated: true,
      user: { id: 'u-1', role: 'CITY_ADMIN', cityId: 'hyd-in' },
    });

    render(
      <PlatformProvider>
        <MemoryRouter>
          <CommunityPartnerPage />
        </MemoryRouter>
      </PlatformProvider>
    );
    expect(await screen.findByText(/Community, Partners & Civic Roadmap/i)).toBeInTheDocument();
    expect(screen.getByText(/never claims unapproved partnerships/i)).toBeInTheDocument();

    render(
      <PlatformProvider>
        <MemoryRouter>
          <AdminGrowthOpsPage />
        </MemoryRouter>
      </PlatformProvider>
    );
    expect(await screen.findByText(/Growth, Partners & Platform Operations/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Product Analytics/i }));
    expect(screen.getByText(/Aggregated operational metrics only/i)).toBeInTheDocument();
  });

  it('renders Phase 12 DataQuality and ModelEvaluation pages with INSUFFICIENT DATA safety', async () => {
    vi.spyOn(AuthContextModule, 'useAuth').mockReturnValue({
      isAuthenticated: true,
      user: { id: 'u-1', role: 'CITY_ADMIN', cityId: 'hyd-in' },
    });

    render(
      <PlatformProvider>
        <MemoryRouter>
          <AdminDataQualityPage />
        </MemoryRouter>
      </PlatformProvider>
    );
    expect(await screen.findByText(/Data Quality Intelligence/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Export Quality Report/i })).toBeInTheDocument();

    render(
      <PlatformProvider>
        <MemoryRouter>
          <AdminModelEvaluationPage />
        </MemoryRouter>
      </PlatformProvider>
    );
    expect(await screen.findByText(/AI Model Evaluation/i)).toBeInTheDocument();
    expect(screen.getByText(/no AI classification runs recorded yet/i)).toBeInTheDocument();
  });

  it('renders accessible Skip Link, server-filtered AdminIncidentsPage, and bulk confirmation dialog', async () => {
    vi.spyOn(AuthContextModule, 'useAuth').mockReturnValue({
      isAuthenticated: true,
      user: { id: 'u-1', role: 'REVIEWER', cityId: 'hyd-in' },
    });

    render(
      <PlatformProvider>
        <MemoryRouter>
          <AppLayout />
        </MemoryRouter>
      </PlatformProvider>
    );
    expect(screen.getByRole('link', { name: /Skip to main content/i })).toHaveAttribute('href', '#main-content');

    render(
      <PlatformProvider>
        <MemoryRouter>
          <AdminIncidentsPage />
        </MemoryRouter>
      </PlatformProvider>
    );
    expect(await screen.findByText('HYD-INC-9')).toBeInTheDocument();
    fireEvent.click(screen.getByLabelText(/Select for bulk action/i));
    fireEvent.click(screen.getByRole('button', { name: /Apply Bulk Action/i }));
    expect(screen.getByText(/Confirm Bulk Incident Action/i)).toBeInTheDocument();
  });

  it('renders Phase 16 PilotEvaluationPage with NOT ENOUGH DATA, metric definitions, and independence guardrails', async () => {
    vi.spyOn(AuthContextModule, 'useAuth').mockReturnValue({
      isAuthenticated: true,
      user: { id: 'u-1', role: 'CITY_ADMIN', cityId: 'hyd-in' },
    });

    render(
      <PlatformProvider>
        <MemoryRouter>
          <PilotEvaluationPage />
        </MemoryRouter>
      </PlatformProvider>
    );
    expect(await screen.findByText(/Pilot Evaluation & Civic Impact/i)).toBeInTheDocument();
    expect(screen.getByText(/Platform Review vs Official Municipal Action/i)).toBeInTheDocument();
    expect(screen.getByText(/Reviewer Queue Operations \(Non-Ranking\)/i)).toBeInTheDocument();
    expect(screen.getByText(/Calculation Definitions/i)).toBeInTheDocument();
    expect(screen.getAllByText(/NOT ENOUGH DATA/i).length).toBeGreaterThan(0);
  });

  it('renders Phase 17 CitiesPage search, city selection, and unsupported city warning', async () => {
    vi.spyOn(AuthContextModule, 'useAuth').mockReturnValue({
      isAuthenticated: false,
      user: null,
    });

    render(
      <PlatformProvider>
        <MemoryRouter>
          <CitiesPage />
        </MemoryRouter>
      </PlatformProvider>
    );

    expect(await screen.findByText('Hyderabad')).toBeInTheDocument();
    expect(screen.getByText('Bengaluru')).toBeInTheDocument();

    const searchInput = screen.getByLabelText(/Search supported cities/i);
    fireEvent.change(searchInput, { target: { value: 'Jaipur' } });
    expect(screen.getByText(/City Not Yet Supported/i)).toBeInTheDocument();

    fireEvent.change(searchInput, { target: { value: '' } });
    fireEvent.click(screen.getByRole('button', { name: /Select Bengaluru/i }));
    expect(localStorage.getItem('groundtruth_city_id')).toBe('blr-in');

    vi.spyOn(AuthContextModule, 'useAuth').mockReturnValue({
      isAuthenticated: true,
      user: { id: 'p-1', role: 'PLATFORM_ADMIN', cityId: 'hyd-in' },
    });
    render(
      <PlatformProvider>
        <MemoryRouter>
          <AdminExpansionPage />
        </MemoryRouter>
      </PlatformProvider>
    );
    expect(await screen.findByText(/India Multi-City Expansion Readiness/i)).toBeInTheDocument();
    expect(screen.getByText(/PILOT_ACTIVE/i)).toBeInTheDocument();
    expect(screen.getByText(/Scalability & Architecture Assessment/i)).toBeInTheDocument();
  });

  it('renders Phase 18 AdminIntelligencePage with insufficient data guard, emerging patterns, and rollback controls', async () => {
    vi.spyOn(AuthContextModule, 'useAuth').mockReturnValue({
      isAuthenticated: true,
      user: { id: 'a-1', role: 'CITY_ADMIN', cityId: 'hyd-in' },
    });

    render(
      <PlatformProvider>
        <MemoryRouter>
          <AdminIntelligencePage />
        </MemoryRouter>
      </PlatformProvider>
    );

    expect(await screen.findByText(/Emerging Issue Detection \(Potential Patterns Only\)/i)).toBeInTheDocument();
    expect(screen.getAllByText(/Insufficient data for reliable prediction\./i).length).toBeGreaterThan(0);
    expect(screen.getByText(/Multi-City Aggregated Comparison/i)).toBeInTheDocument();

    render(
      <PlatformProvider>
        <MemoryRouter>
          <AdminModelEvaluationPage />
        </MemoryRouter>
      </PlatformProvider>
    );
    expect(await screen.findByText(/Model Version, Drift & Rollback Control/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Switch \/ Rollback to placeholder/i })).toBeInTheDocument();
  });

  it('handles ReportUpload clearing file to null without null-size crash and links Report cards to incidentId', () => {
    const origCreate = globalThis.URL.createObjectURL;
    const origRevoke = globalThis.URL.revokeObjectURL;
    globalThis.URL.createObjectURL = vi.fn(() => 'blob:mock-preview');
    globalThis.URL.revokeObjectURL = vi.fn();
    try {
      const sampleFile = new File(['abc'], 'pothole.jpg', { type: 'image/jpeg' });
      const { rerender } = render(<ReportUpload file={sampleFile} onFileChange={vi.fn()} />);
      expect(screen.getByText(/pothole\.jpg/i)).toBeInTheDocument();
      rerender(<ReportUpload file={null} onFileChange={vi.fn()} />);
      expect(screen.getByText(/Click to upload civic issue photo/i)).toBeInTheDocument();

      render(
        <MemoryRouter>
          <IncidentCard incident={{ id: 'rep-1', incidentId: 'inc-99', referenceCode: 'HYD-RPT-1' }} />
        </MemoryRouter>
      );
      expect(screen.getByRole('link', { name: /Details/i })).toHaveAttribute('href', '/incidents/inc-99');
    } finally {
      globalThis.URL.createObjectURL = origCreate;
      globalThis.URL.revokeObjectURL = origRevoke;
    }
  });
});
