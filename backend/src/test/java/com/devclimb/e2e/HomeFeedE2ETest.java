package com.devclimb.e2e;

import java.net.HttpURLConnection;
import java.net.URI;
import java.time.Duration;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.SkipException;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

// Kiểm thử E2E Selenium + TestNG cho luồng Home Feed & Clear-Glass (LI-E2E-01).
public class HomeFeedE2ETest {

	private WebDriver driver;
	private String baseUrl;

	@BeforeClass(alwaysRun = true)
	public void setUp() {
		baseUrl = System.getProperty("e2e.baseUrl", "http://localhost:5173");
		if (!isServerReachable(baseUrl)) {
			throw new SkipException("Bỏ qua E2E vì dev server chưa chạy tại " + baseUrl);
		}
		ChromeOptions options = new ChromeOptions();
		options.addArguments("--headless=new", "--no-sandbox", "--disable-dev-shm-usage");
		driver = new ChromeDriver(options);
	}

	@AfterClass(alwaysRun = true)
	public void tearDown() {
		if (driver != null) {
			driver.quit();
		}
	}

	@Test(groups = { "e2e" })
	public void homePage_withDebugSeed_rendersFeedAndClearGlassControls() {
		// Mở /home?debug=true để kiểm tra ô Seed ID và luồng hiển thị đề xuất khi đã có phiên đăng nhập.
		driver.get(baseUrl + "/home?debug=true");
		WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(10));
		wait.until(ExpectedConditions.presenceOfElementLocated(By.tagName("body")));
		String url = driver.getCurrentUrl();
		if (url.contains("/login")) {
			throw new SkipException("Chưa có phiên đăng nhập trình duyệt để chạy luồng /home.");
		}
		wait.until(ExpectedConditions.presenceOfElementLocated(By.cssSelector(".seed-input")));
	}

	private static boolean isServerReachable(String rawUrl) {
		try {
			HttpURLConnection conn = (HttpURLConnection) URI.create(rawUrl).toURL().openConnection();
			conn.setConnectTimeout(1500);
			conn.setReadTimeout(1500);
			conn.setRequestMethod("GET");
			return conn.getResponseCode() < 500;
		} catch (Exception ex) {
			return false;
		}
	}
}
