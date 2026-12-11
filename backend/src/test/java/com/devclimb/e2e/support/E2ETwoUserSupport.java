package com.devclimb.e2e.support;

import java.net.HttpURLConnection;
import java.net.URI;
import java.time.Duration;
import java.util.UUID;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.ITestResult;
import org.testng.SkipException;
import org.testng.annotations.AfterClass;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;

// Lớp nền cho test cần HAI người dùng cùng lúc: A là chủ cộng đồng, B là thành viên, mỗi người một Chrome riêng.
// Các hàm của E2ESupport làm việc trên biến driver, nên gọi asA() / asB() trước để chọn người đang thao tác.
// Test GHI DỮ LIỆU THẬT vào database backend đang trỏ tới; cộng đồng tạo ra được xoá khi test xong.
public abstract class E2ETwoUserSupport extends E2ESupport {

	// Dài hơn mức 15 giây của E2ESupport vì database trên cloud có lúc phản hồi chậm.
	private static final Duration TWO_USER_TIMEOUT = Duration.ofSeconds(30);

	protected WebDriver driverA;
	protected WebDriver driverB;
	protected String communityName;
	protected String nameOfB;

	// Thay cho openBrowser của lớp cha: mở hai trình duyệt, đăng nhập, A tạo cộng đồng công khai và B tham gia.
	@Override
	@BeforeClass(alwaysRun = true)
	public void openBrowser() {
		requireServer(E2EConfig.BASE_URL);
		requireServer(System.getProperty("e2e.apiUrl", "http://localhost:8080") + "/api/auth/me");
		String emailA = account(E2EConfig.A_EMAIL, "E2E_A_EMAIL");
		String passwordA = account(E2EConfig.A_PASSWORD, "E2E_A_PASSWORD");
		String emailB = account(E2EConfig.B_EMAIL, "E2E_B_EMAIL");
		String passwordB = account(E2EConfig.B_PASSWORD, "E2E_B_PASSWORD");

		driverA = newBrowser();
		driverB = newBrowser();
		try {
			asA();
			logIn(emailA, passwordA);
			asB();
			logIn(emailB, passwordB);
			nameOfB = waitForVisible(By.cssSelector(".member-name")).getText().strip();
			createCommunityAndJoin();
		} catch (RuntimeException | AssertionError error) {
			screenshotBoth("setup-" + getClass().getSimpleName());
			throw error;
		}
	}

	@AfterMethod(alwaysRun = true)
	public void screenshotOnFailure(ITestResult result) {
		if (result.getStatus() == ITestResult.FAILURE) {
			screenshotBoth(result.getMethod().getMethodName());
		}
	}

	// Xoá cộng đồng (backend xoá luôn bài, cảnh cáo, thành viên) rồi đóng cả hai trình duyệt.
	@Override
	@AfterClass(alwaysRun = true)
	public void closeBrowser() {
		try {
			if (communityName != null) {
				asA();
				open("/community/" + communityName + "/settings");
				click(By.xpath("//button[normalize-space()='Danger zone']"));
				click(By.xpath("//button[normalize-space()='Delete community']"));
				click(By.cssSelector("label.acknowledge input"));
				type(By.cssSelector("label.confirm-name input"), communityName);
				click(By.xpath("//button[normalize-space()='Delete this community']"));
				wait.until(ExpectedConditions.not(ExpectedConditions.urlContains("/settings")));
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

	protected void asA() {
		use(driverA);
	}

	protected void asB() {
		use(driverB);
	}

	protected void openCommunity() {
		open("/community/" + communityName);
	}

	// Chờ tới khi bấm được (không chỉ nhìn thấy), để không bấm vào nút đang bị khoá.
	@Override
	protected void click(By locator) {
		wait.until(ExpectedConditions.elementToBeClickable(locator)).click();
	}

	private void use(WebDriver browser) {
		driver = browser;
		wait = new WebDriverWait(browser, TWO_USER_TIMEOUT);
	}

	private void createCommunityAndJoin() {
		String name = "e2e-" + UUID.randomUUID().toString().substring(0, 8);
		asA();
		open("/communities/new");
		type(By.xpath("//label[normalize-space()='Community name']/following::input[1]"), name);
		click(By.xpath("//label[.//b[normalize-space()='Public']]"));
		click(By.xpath("//button[normalize-space()='Create community']"));
		wait.until(ExpectedConditions.urlContains("/community/" + name));
		communityName = name;

		asB();
		openCommunity();
		click(By.xpath("//button[normalize-space()='Join']"));
		waitForVisible(By.xpath("//button[normalize-space()='Create post']"));
	}

	private void logIn(String email, String password) {
		loginWithUi(email, password);
		try {
			wait.until(ExpectedConditions.not(ExpectedConditions.urlContains("/login")));
		} catch (TimeoutException exception) {
			// Đưa chữ đang hiện trên trang vào lỗi để biết vì sao không đăng nhập được.
			String page = textOf(By.cssSelector(".form-side")).replace('\n', ' ');
			throw new AssertionError("Không đăng nhập được " + email + ". Trang đang hiện: " + page, exception);
		}
		open("/home");
		waitForVisible(By.cssSelector(".member-name"));
	}

	private void screenshotBoth(String name) {
		for (WebDriver browser : new WebDriver[] { driverA, driverB }) {
			if (browser != null) {
				use(browser);
				String path = screenshot(name + (browser == driverA ? "-A" : "-B"));
				System.out.println("[E2E] Ảnh màn hình: " + path);
			}
		}
	}

	// Chạy kèm -De2e.headed=true nếu muốn nhìn thấy trình duyệt.
	private static WebDriver newBrowser() {
		ChromeOptions options = new ChromeOptions();
		options.addArguments("--window-size=1440,900", "--disable-gpu");
		if (!Boolean.getBoolean("e2e.headed")) {
			options.addArguments("--headless=new");
		}
		return new ChromeDriver(options);
	}

	// Thiếu tài khoản thì E2EConfig.require ném SkipException.
	private static String account(String value, String name) {
		if (value == null) {
			E2EConfig.require(name);
		}
		return value;
	}

	private static void requireServer(String url) {
		try {
			probe(url);
		} catch (java.io.IOException exception) {
			// Vite 8 có thể chỉ nghe trên IPv6 trong khi Java thử IPv4 cho "localhost"; trình duyệt thì vẫn vào được.
			String ipv6Url = url.replaceFirst("://localhost(?=[/:]|$)", "://[::1]");
			try {
				if (ipv6Url.equals(url)) {
					throw exception;
				}
				probe(ipv6Url);
			} catch (java.io.IOException ipv6Exception) {
				throw skip("server chưa chạy tại " + url);
			}
		}
	}

	private static void probe(String url) throws java.io.IOException {
		HttpURLConnection connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
		connection.setConnectTimeout(1500);
		connection.setReadTimeout(10000);
		if (connection.getResponseCode() >= 500) {
			throw skip("server lỗi tại " + url);
		}
	}

	private static SkipException skip(String reason) {
		System.out.println("[E2E] BỎ QUA: " + reason);
		return new SkipException(reason);
	}
}
