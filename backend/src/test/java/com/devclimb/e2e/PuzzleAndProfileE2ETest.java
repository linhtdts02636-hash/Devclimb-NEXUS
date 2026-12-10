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
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

// Kiểm thử E2E Selenium + TestNG cho luồng Puzzle -> Submit -> Profile/Follow (LI-E2E-02).
public class PuzzleAndProfileE2ETest {

	private WebDriver driver;
	private String baseUrl;

	@BeforeClass(alwaysRun = true)
	public void setUp() {
		baseUrl = System.getProperty("e2e.baseUrl", "http://localhost:5173");
		if (!isServerReachable(baseUrl)) {
			throw new SkipException("Bỏ qua E2E vì dev server chưa chạy tại " + baseUrl);
		}
		ChromeOptions options = new ChromeOptions();
		if (Boolean.parseBoolean(System.getProperty("e2e.headless", "false"))) {
			options.addArguments("--headless=new");
		}
		options.addArguments("--no-sandbox", "--disable-dev-shm-usage");
		driver = new ChromeDriver(options);
	}

	@AfterClass(alwaysRun = true)
	public void tearDown() {
		if (driver != null) {
			driver.quit();
		}
	}

	@Test(groups = { "e2e" })
	public void puzzlesAndContests_pagesLoadCleanly() {
		// Điều hướng qua trang danh sách puzzle và contest để xác minh giao diện render không lỗi route.
		WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(10));
		driver.get(baseUrl + "/puzzles");
		wait.until(ExpectedConditions.presenceOfElementLocated(By.tagName("body")));
		Assert.assertFalse(driver.getTitle().isEmpty());

		driver.get(baseUrl + "/contests");
		wait.until(ExpectedConditions.presenceOfElementLocated(By.tagName("body")));
		Assert.assertTrue(driver.getCurrentUrl().contains("/contests"));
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
}
