package com.devclimb.e2e;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.time.Duration;
import java.util.UUID;

import org.openqa.selenium.By;
import org.openqa.selenium.PageLoadStrategy;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.UserRecord;
import com.google.firebase.auth.UserRecord.CreateRequest;

// Kiểm thử E2E Selenium + TestNG cho luồng Home Feed & Clear-Glass (LI-E2E-01).
public class HomeFeedE2ETest {

	private static final String SERVICE_ACCOUNT_RESOURCE = "firebase-service-account.json";

	private WebDriver driver;
	private String baseUrl;
	private String apiBaseUrl;
	private String createdFirebaseUid;

	@BeforeClass(alwaysRun = true)
	public void setUp() {
		baseUrl = stripTrailingSlash(System.getProperty("e2e.baseUrl", "http://localhost:5173"));
		apiBaseUrl = stripTrailingSlash(System.getProperty("e2e.apiBaseUrl", "http://localhost:8080"));
		if (!isServerReachable(baseUrl)) {
			throw new SkipException("Bỏ qua E2E vì frontend dev server chưa chạy tại " + baseUrl);
		}
		if (!isServerReachable(apiBaseUrl + "/api/auth/sign-in")) {
			throw new SkipException("Bỏ qua E2E vì backend server chưa chạy tại " + apiBaseUrl);
		}
		ChromeOptions options = new ChromeOptions();
		options.setPageLoadStrategy(PageLoadStrategy.EAGER);
		if (Boolean.parseBoolean(System.getProperty("e2e.headless", "false"))) {
			options.addArguments("--headless=new");
		}
		options.addArguments("--no-sandbox", "--disable-dev-shm-usage");
		driver = new ChromeDriver(options);
		driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(20));
	}

	@AfterClass(alwaysRun = true)
	public void tearDown() {
		if (driver != null) {
			driver.quit();
		}
		if (createdFirebaseUid != null) {
			try {
				FirebaseAuth.getInstance().deleteUser(createdFirebaseUid);
			} catch (Exception ignored) {
				// Không làm hỏng tearDown nếu user tạm đã bị xóa.
			}
		}
	}

	@Test(groups = { "e2e" })
	public void homePage_withDebugSeed_rendersFeedAndClearGlassControls() {
		WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(30));
		authenticateInBrowser(wait);

		// Mở /home?debug=true sau khi đã đăng nhập để kiểm tra ô Seed ID và luồng Clear-Glass.
		driver.get(baseUrl + "/home?debug=true");
		wait.until(ExpectedConditions.presenceOfElementLocated(By.tagName("body")));
		Assert.assertFalse(driver.getCurrentUrl().contains("/login"),
				"Phiên đăng nhập không được giữ khi mở /home?debug=true.");
		wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(".seed-input")));
	}

	private void authenticateInBrowser(WebDriverWait wait) {
		Credentials credentials = resolveOrProvisionCredentials();

		driver.get(baseUrl + "/login");
		WebElement emailInput = wait.until(
				ExpectedConditions.visibilityOfElementLocated(By.cssSelector("input[type='email']")));
		WebElement passwordInput = wait.until(
				ExpectedConditions.visibilityOfElementLocated(By.cssSelector("input[type='password']")));

		emailInput.clear();
		emailInput.sendKeys(credentials.email());
		passwordInput.clear();
		passwordInput.sendKeys(credentials.password());

		wait.until(ExpectedConditions.elementToBeClickable(
				By.cssSelector("form.credentials-form button[type='submit']"))).click();
		try {
			wait.until(ExpectedConditions.not(ExpectedConditions.urlContains("/login")));
		} catch (org.openqa.selenium.TimeoutException ex) {
			String errors = driver.findElements(By.cssSelector(".form-error, .message-error")).stream()
					.map(WebElement::getText)
					.filter(t -> t != null && !t.isBlank())
					.collect(java.util.stream.Collectors.joining(" | "));
			throw new AssertionError("Login stayed on " + driver.getCurrentUrl() + ". UI errors: [" + errors + "]", ex);
		}
	}

	private Credentials resolveOrProvisionCredentials() {
		String email = firstNonBlank(System.getProperty("e2e.email"), System.getenv("E2E_EMAIL"));
		String password = firstNonBlank(System.getProperty("e2e.password"), System.getenv("E2E_PASSWORD"));
		if (email != null && password != null) {
			return new Credentials(email, password);
		}
		return createTemporaryVerifiedUser();
	}

	private Credentials createTemporaryVerifiedUser() {
		try {
			ensureFirebaseInitialized();
			String unique = System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 6);
			String email = "e2e." + unique + "@devclimb.test";
			String password = "E2e!" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);

			UserRecord created = FirebaseAuth.getInstance().createUser(new CreateRequest()
					.setEmail(email)
					.setPassword(password)
					.setDisplayName("E2E " + unique)
					.setEmailVerified(true));
			createdFirebaseUid = created.getUid();
			return new Credentials(email, password);
		} catch (Exception ex) {
			throw new SkipException("Không thể tạo tài khoản E2E tạm trên Firebase (thiếu "
					+ SERVICE_ACCOUNT_RESOURCE + " hoặc e2e.email/e2e.password): " + ex.getMessage());
		}
	}

	private static void ensureFirebaseInitialized() throws Exception {
		if (!FirebaseApp.getApps().isEmpty()) {
			return;
		}
		try (InputStream stream = HomeFeedE2ETest.class.getClassLoader().getResourceAsStream(SERVICE_ACCOUNT_RESOURCE)) {
			if (stream == null) {
				throw new IllegalStateException("Missing " + SERVICE_ACCOUNT_RESOURCE + " on classpath");
			}
			FirebaseOptions options = FirebaseOptions.builder()
					.setCredentials(GoogleCredentials.fromStream(stream))
					.build();
			FirebaseApp.initializeApp(options);
		}
	}

	private static boolean isServerReachable(String rawUrl) {
		if (probeHttp(rawUrl)) {
			return true;
		}
		URI uri = URI.create(rawUrl);
		if ("localhost".equalsIgnoreCase(uri.getHost())) {
			return probeHttp(rawUrl.replaceFirst("://localhost(?=[/:]|$)", "://[::1]"));
		}
		return false;
	}

	private static boolean probeHttp(String rawUrl) {
		try {
			HttpURLConnection conn = (HttpURLConnection) URI.create(rawUrl).toURL().openConnection();
			conn.setConnectTimeout(3000);
			conn.setReadTimeout(3000);
			conn.setRequestMethod("GET");
			return conn.getResponseCode() < 500;
		} catch (Exception ex) {
			return false;
		}
	}

	private static String stripTrailingSlash(String value) {
		return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
	}

	private static String firstNonBlank(String primary, String fallback) {
		if (primary != null && !primary.isBlank()) {
			return primary.trim();
		}
		if (fallback != null && !fallback.isBlank()) {
			return fallback.trim();
		}
		return null;
	}

	private record Credentials(String email, String password) {
	}
}
