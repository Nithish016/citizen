package com.groundtruth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private Cors cors = new Cors();
    private Jwt jwt = new Jwt();
    private City city = new City();
    private Ai ai = new Ai();
    private Priority priority = new Priority();
    private Duplicate duplicate = new Duplicate();
    private RateLimit rateLimit = new RateLimit();
    private MapConfig map = new MapConfig();
    private Storage storage = new Storage();
    private Features features = new Features();
    private String releaseVersion = "1.14.0";
    private boolean maintenanceMode = false;

    public Cors getCors() { return cors; }
    public void setCors(Cors cors) { this.cors = cors; }
    public Jwt getJwt() { return jwt; }
    public void setJwt(Jwt jwt) { this.jwt = jwt; }
    public City getCity() { return city; }
    public void setCity(City city) { this.city = city; }
    public Ai getAi() { return ai; }
    public void setAi(Ai ai) { this.ai = ai; }
    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }
    public Duplicate getDuplicate() { return duplicate; }
    public void setDuplicate(Duplicate duplicate) { this.duplicate = duplicate; }
    public RateLimit getRateLimit() { return rateLimit; }
    public void setRateLimit(RateLimit rateLimit) { this.rateLimit = rateLimit; }
    public MapConfig getMap() { return map; }
    public void setMap(MapConfig map) { this.map = map; }
    public Storage getStorage() { return storage; }
    public void setStorage(Storage storage) { this.storage = storage; }
    public Features getFeatures() { return features; }
    public void setFeatures(Features features) { this.features = features; }
    public String getReleaseVersion() { return releaseVersion; }
    public void setReleaseVersion(String releaseVersion) { this.releaseVersion = releaseVersion; }
    public boolean isMaintenanceMode() { return maintenanceMode; }
    public void setMaintenanceMode(boolean maintenanceMode) { this.maintenanceMode = maintenanceMode; }

    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>(List.of("http://localhost:5173"));
        public List<String> getAllowedOrigins() { return allowedOrigins; }
        public void setAllowedOrigins(List<String> allowedOrigins) { this.allowedOrigins = allowedOrigins; }
    }

    public static class Jwt {
        private String secret;
        private long expirationMs = 86400000L;
        public String getSecret() { return secret; }
        public void setSecret(String secret) { this.secret = secret; }
        public long getExpirationMs() { return expirationMs; }
        public void setExpirationMs(long expirationMs) { this.expirationMs = expirationMs; }
    }

    public static class City {
        private String defaultId = "hyd-in";
        private String defaultName = "Hyderabad";
        private String defaultState = "Telangana";
        private String defaultCountry = "India";
        private String defaultPrefix = "HYD";
        private double defaultLat = 17.3850;
        private double defaultLng = 78.4867;
        public String getDefaultId() { return defaultId; }
        public void setDefaultId(String defaultId) { this.defaultId = defaultId; }
        public String getDefaultName() { return defaultName; }
        public void setDefaultName(String defaultName) { this.defaultName = defaultName; }
        public String getDefaultState() { return defaultState; }
        public void setDefaultState(String defaultState) { this.defaultState = defaultState; }
        public String getDefaultCountry() { return defaultCountry; }
        public void setDefaultCountry(String defaultCountry) { this.defaultCountry = defaultCountry; }
        public String getDefaultPrefix() { return defaultPrefix; }
        public void setDefaultPrefix(String defaultPrefix) { this.defaultPrefix = defaultPrefix; }
        public double getDefaultLat() { return defaultLat; }
        public void setDefaultLat(double defaultLat) { this.defaultLat = defaultLat; }
        public double getDefaultLng() { return defaultLng; }
        public void setDefaultLng(double defaultLng) { this.defaultLng = defaultLng; }
    }

    public static class Ai {
        private String provider = "placeholder";
        private String apiKey = "";
        private String model = "gemini-2.5-flash";
        private String baseUrl = "";
        private int timeoutMs = 15000;
        private int maxRetries = 2;
        private long retryBackoffMs = 600L;
        private int dailyLimitPerCity = 1000;
        private double estimatedCostPerCallUsd = 0.002;
        private String defaultPromptLanguage = "en";
        private String imageSimilarityProvider = "none";
        private String imageSimilarityEndpoint = "";

        public String getProvider() { return provider; }
        public void setProvider(String provider) { this.provider = provider; }
        public String getApiKey() { return apiKey; }
        public void setApiKey(String apiKey) { this.apiKey = apiKey; }
        public String getModel() { return model; }
        public void setModel(String model) { this.model = model; }
        public String getBaseUrl() { return baseUrl; }
        public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
        public int getTimeoutMs() { return timeoutMs; }
        public void setTimeoutMs(int timeoutMs) { this.timeoutMs = timeoutMs; }
        public int getMaxRetries() { return maxRetries; }
        public void setMaxRetries(int maxRetries) { this.maxRetries = maxRetries; }
        public long getRetryBackoffMs() { return retryBackoffMs; }
        public void setRetryBackoffMs(long retryBackoffMs) { this.retryBackoffMs = retryBackoffMs; }
        public int getDailyLimitPerCity() { return dailyLimitPerCity; }
        public void setDailyLimitPerCity(int dailyLimitPerCity) { this.dailyLimitPerCity = dailyLimitPerCity; }
        public double getEstimatedCostPerCallUsd() { return estimatedCostPerCallUsd; }
        public void setEstimatedCostPerCallUsd(double estimatedCostPerCallUsd) { this.estimatedCostPerCallUsd = estimatedCostPerCallUsd; }
        public String getDefaultPromptLanguage() { return defaultPromptLanguage; }
        public void setDefaultPromptLanguage(String defaultPromptLanguage) { this.defaultPromptLanguage = defaultPromptLanguage; }
        public String getImageSimilarityProvider() { return imageSimilarityProvider; }
        public void setImageSimilarityProvider(String imageSimilarityProvider) { this.imageSimilarityProvider = imageSimilarityProvider; }
        public String getImageSimilarityEndpoint() { return imageSimilarityEndpoint; }
        public void setImageSimilarityEndpoint(String imageSimilarityEndpoint) { this.imageSimilarityEndpoint = imageSimilarityEndpoint; }

        public boolean isConfigured() {
            return apiKey != null && !apiKey.isBlank() && !"placeholder".equalsIgnoreCase(provider);
        }

        public boolean isImageSimilarityConfigured() {
            return imageSimilarityProvider != null
                    && !imageSimilarityProvider.isBlank()
                    && !"none".equalsIgnoreCase(imageSimilarityProvider)
                    && imageSimilarityEndpoint != null
                    && !imageSimilarityEndpoint.isBlank();
        }
    }

    public static class Priority {
        private double severityWeight = 0.40;
        private double corroborationWeight = 0.25;
        private double impactWeight = 0.20;
        private double confidenceWeight = 0.15;

        public double getSeverityWeight() { return severityWeight; }
        public void setSeverityWeight(double severityWeight) { this.severityWeight = severityWeight; }
        public double getCorroborationWeight() { return corroborationWeight; }
        public void setCorroborationWeight(double corroborationWeight) { this.corroborationWeight = corroborationWeight; }
        public double getImpactWeight() { return impactWeight; }
        public void setImpactWeight(double impactWeight) { this.impactWeight = impactWeight; }
        public double getConfidenceWeight() { return confidenceWeight; }
        public void setConfidenceWeight(double confidenceWeight) { this.confidenceWeight = confidenceWeight; }
    }

    public static class Duplicate {
        private double searchRadiusMeters = 300.0;
        private long timeWindowHours = 168L;
        private double minSuggestionScore = 0.40;

        public double getSearchRadiusMeters() { return searchRadiusMeters; }
        public void setSearchRadiusMeters(double searchRadiusMeters) { this.searchRadiusMeters = searchRadiusMeters; }
        public long getTimeWindowHours() { return timeWindowHours; }
        public void setTimeWindowHours(long timeWindowHours) { this.timeWindowHours = timeWindowHours; }
        public double getMinSuggestionScore() { return minSuggestionScore; }
        public void setMinSuggestionScore(double minSuggestionScore) { this.minSuggestionScore = minSuggestionScore; }
    }

    public static class RateLimit {
        private int authMaxPerMinute = 20;
        private int reportMaxPerMinute = 10;
        private int feedbackMaxPerMinute = 15;
        private boolean trustForwardedHeaders = false;

        public int getAuthMaxPerMinute() { return authMaxPerMinute; }
        public void setAuthMaxPerMinute(int authMaxPerMinute) { this.authMaxPerMinute = authMaxPerMinute; }
        public int getReportMaxPerMinute() { return reportMaxPerMinute; }
        public void setReportMaxPerMinute(int reportMaxPerMinute) { this.reportMaxPerMinute = reportMaxPerMinute; }
        public int getFeedbackMaxPerMinute() { return feedbackMaxPerMinute; }
        public void setFeedbackMaxPerMinute(int feedbackMaxPerMinute) { this.feedbackMaxPerMinute = feedbackMaxPerMinute; }
        public boolean isTrustForwardedHeaders() { return trustForwardedHeaders; }
        public void setTrustForwardedHeaders(boolean trustForwardedHeaders) { this.trustForwardedHeaders = trustForwardedHeaders; }
    }

    public static class MapConfig {
        private String geocodingProvider = "none";
        private String geocodingUrl = "";
        private String geocodingApiKey = "";

        public String getGeocodingProvider() { return geocodingProvider; }
        public void setGeocodingProvider(String geocodingProvider) { this.geocodingProvider = geocodingProvider; }
        public String getGeocodingUrl() { return geocodingUrl; }
        public void setGeocodingUrl(String geocodingUrl) { this.geocodingUrl = geocodingUrl; }
        public String getGeocodingApiKey() { return geocodingApiKey; }
        public void setGeocodingApiKey(String geocodingApiKey) { this.geocodingApiKey = geocodingApiKey; }
    }

    public static class Storage {
        private String provider = "placeholder";
        private String localUploadDir = "private-uploads";
        private int maxImageDimension = 1920;
        private String cloudinaryCloudName = "";
        private String cloudinaryApiKey = "";
        private String cloudinaryApiSecret = "";

        public String getProvider() { return provider; }
        public void setProvider(String provider) { this.provider = provider; }
        public String getLocalUploadDir() { return localUploadDir; }
        public void setLocalUploadDir(String localUploadDir) { this.localUploadDir = localUploadDir; }
        public int getMaxImageDimension() { return maxImageDimension; }
        public void setMaxImageDimension(int maxImageDimension) { this.maxImageDimension = maxImageDimension; }
        public String getCloudinaryCloudName() { return cloudinaryCloudName; }
        public void setCloudinaryCloudName(String cloudinaryCloudName) { this.cloudinaryCloudName = cloudinaryCloudName; }
        public String getCloudinaryApiKey() { return cloudinaryApiKey; }
        public void setCloudinaryApiKey(String cloudinaryApiKey) { this.cloudinaryApiKey = cloudinaryApiKey; }
        public String getCloudinaryApiSecret() { return cloudinaryApiSecret; }
        public void setCloudinaryApiSecret(String cloudinaryApiSecret) { this.cloudinaryApiSecret = cloudinaryApiSecret; }

        public boolean isConfigured() {
            return !"placeholder".equalsIgnoreCase(provider)
                    && cloudinaryCloudName != null && !cloudinaryCloudName.isBlank()
                    && cloudinaryApiKey != null && !cloudinaryApiKey.isBlank()
                    && cloudinaryApiSecret != null && !cloudinaryApiSecret.isBlank();
        }
    }

    public static class Features {
        private boolean aiAnalysisEnabled = true;
        private boolean predictiveAnalyticsEnabled = true;
        private boolean publicDiscussionsEnabled = true;
        private boolean partnerApplicationsEnabled = true;

        public boolean isAiAnalysisEnabled() { return aiAnalysisEnabled; }
        public void setAiAnalysisEnabled(boolean aiAnalysisEnabled) { this.aiAnalysisEnabled = aiAnalysisEnabled; }
        public boolean isPredictiveAnalyticsEnabled() { return predictiveAnalyticsEnabled; }
        public void setPredictiveAnalyticsEnabled(boolean predictiveAnalyticsEnabled) { this.predictiveAnalyticsEnabled = predictiveAnalyticsEnabled; }
        public boolean isPublicDiscussionsEnabled() { return publicDiscussionsEnabled; }
        public void setPublicDiscussionsEnabled(boolean publicDiscussionsEnabled) { this.publicDiscussionsEnabled = publicDiscussionsEnabled; }
        public boolean isPartnerApplicationsEnabled() { return partnerApplicationsEnabled; }
        public void setPartnerApplicationsEnabled(boolean partnerApplicationsEnabled) { this.partnerApplicationsEnabled = partnerApplicationsEnabled; }
    }
}
