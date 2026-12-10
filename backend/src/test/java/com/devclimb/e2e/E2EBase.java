package com.devclimb.e2e;

import java.net.HttpURLConnection;
import java.net.URI;
import java.time.Duration;
import java.util.UUID;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.SkipException;

// Phần dùng chung cho các test E2E cần HAI người dùng: A là chủ cộng đồng, B là thành viên. Mỗi người một Chrome riêng.
// Tài khoản lấy từ biến môi trường E2E_A_EMAIL, E2E_A_PASSWORD, E2E_B_EMAIL, E2E_B_PASSWORD, không ghi vào code.
// Test GHI DỮ LIỆU THẬT vào database mà backend đang trỏ tới; cộng đồng tạo ra được xoá khi test xong.
abstract class E2EBase {

	protected WebDriver driverA;
	protected WebDriver driverB;
	protected String baseUrl;
	protected String communityName;
	protected String nameOfB;

	protected void openSessions() {
		baseUrl = System.getProperty("e2e.baseUrl", "http://localhost:5173");
		String apiUrl = System.getProperty("e2e.apiUrl", "http://localhost:8080");
		requireServer(baseUrl);
		requireServer(apiUrl + "/api/auth/me");
		String emailA = requireEnv("E2E_A_EMAIL");
		String passwordA = requireEnv("E2E_A_PASSWORD");
		String emailB = requireEnv("E2E_B_EMAIL");
		String passwordB = requireEnv("E2E_B_PASSWORD");

		driverA = newBrowser();
		driverB = newBrowser();
		logIn(driverA, emailA, passwordA);
		logIn(driverB, emailB, passwordB);
		nameOfB = visible(driverB, By.cssSelector(".member-name")).getText().strip();
	}

	// A tạo cộng đồng công khai, B vào tham gia.
	protected void createCommunityAndJoin() {
		String name = "e2e-" + UUID.randomUUID().toString().substring(0, 8);
		driverA.get(baseUrl + "/communities/new");
		visible(driverA, By.xpath("//label[normalize-space()='Community name']/following::input[1]")).sendKeys(name);
		click(driverA, By.xpath("//label[.//b[normalize-space()='Public']]"));
		click(driverA, By.xpath("//button[normalize-space()='Create community']"));
		waitFor(driverA).until(ExpectedConditions.urlContains("/community/" + name));
		communityName = name;

		openCommunity(driverB);
		click(driverB, By.xpath("//button[normalize-space()='Join']"));
		visible(driverB, By.xpath("//button[normalize-space()='Create post']"));
	}

	// Xoá cộng đồng (backend xoá luôn bài, cảnh cáo, thành viên) rồi đóng trình duyệt.
	protected void closeSessions() {
		try {
			if (communityName != null) {
				driverA.get(baseUrl + "/community/" + communityName + "/settings");
				click(driverA, By.xpath("//button[normalize-space()='Danger zone']"));
				click(driverA, By.xpath("//button[normalize-space()='Delete community']"));
				click(driverA, By.cssSelector("label.acknowledge input"));
				visible(driverA, By.cssSelector("label.confirm-name input")).sendKeys(communityName);
				click(driverA, By.xpath("//button[normalize-space()='Delete this community']"));
				waitFor(driverA).until(ExpectedConditions.not(ExpectedConditions.urlContains("/settings")));
			}
		} catch (RuntimeException exception) {
			System.out.println("[E2E] Không xoá được cộng đồng " + communityName + ", hãy xoá tay.");
		} finally {
			if (driverA != null) {
				driverA.quit();
			}
			if (driverB != null) {
				driverB.quit();
			}
		}
	}

	protected void openCommunity(WebDriver driver) {
		driver.get(baseUrl + "/community/" + communityName);
	}

	protected static WebDriverWait waitFor(WebDriver driver) {
		return new WebDriverWait(driver, Duration.ofSeconds(30));
	}

	protected static WebElement visible(WebDriver driver, By locator) {
		return waitFor(driver).until(ExpectedConditions.visibilityOfElementLocated(locator));
	}

	protected static void click(WebDriver driver, By locator) {
		waitFor(driver).until(ExpectedConditions.elementToBeClickable(locator)).click();
	}

	// Chạy kèm -De2e.headed=true nếu muốn nhìn thấy trình duyệt.
	private static WebDriver newBrowser() {
		ChromeOptions options = new ChromeOptions();
		options.addArguments("--window-size=1400,900", "--no-sandbox", "--disable-dev-shm-usage");
		if (!Boolean.getBoolean("e2e.headed")) {
			options.addArguments("--headless=new");
		}
		return new ChromeDriver(options);
	}

	private void logIn(WebDriver driver, String email, String password) {
		driver.get(baseUrl + "/login");
		visible(driver, By.cssSelector("input[type='email']")).sendKeys(email);
		driver.findElement(By.cssSelector("input[type='password']")).sendKeys(password);
		click(driver, By.cssSelector("form.credentials-form button[type='submit']"));
		try {
			waitFor(driver).until(ExpectedConditions.not(ExpectedConditions.urlContains("/login")));
		} catch (TimeoutException exception) {
			// Đưa chữ đang hiện trên trang vào lỗi để biết vì sao không đăng nhập được (sai mật khẩu, chưa xác thực...).
			String page = driver.findElement(By.cssSelector(".form-side")).getText().replace('\n', ' ');
			throw new AssertionError("Không đăng nhập được " + email + ". Trang đang hiện: " + page, exception);
		}
		driver.get(baseUrl + "/home");
		visible(driver, By.cssSelector(".member-name"));
	}

	private static String requireEnv(String name) {
		String value = System.getenv(name);
		if (value == null || value.isBlank()) {
			throw skip("thiếu biến môi trường " + name);
		}
		return value;
	}

	private static void requireServer(String url) {
		try {
			HttpURLConnection connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
			connection.setConnectTimeout(1500);
			connection.setReadTimeout(10000);
			if (connection.getResponseCode() >= 500) {
				throw skip("server lỗi tại " + url);
			}
		} catch (java.io.IOException exception) {
			throw skip("server chưa chạy tại " + url);
		}
	}

	private static SkipException skip(String reason) {
		System.out.println("[E2E] BỎ QUA: " + reason);
		return new SkipException(reason);
	}
}
