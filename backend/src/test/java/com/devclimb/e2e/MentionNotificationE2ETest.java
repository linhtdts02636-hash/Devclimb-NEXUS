package com.devclimb.e2e;

import java.time.Duration;
import java.util.UUID;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

// KH-E2E-02. A đăng bài @B -> trình duyệt của B (không tải lại trang) tăng số trên chuông, bấm vào mở đúng bài, và hiện toast.
// Chuông và toast tách thành hai test để lỗi của cái này không che mất cái kia.
public class MentionNotificationE2ETest extends E2EBase {

	@BeforeClass(alwaysRun = true)
	public void setUp() {
		openSessions();
		createCommunityAndJoin();
	}

	@AfterClass(alwaysRun = true)
	public void tearDown() {
		closeSessions();
	}

	@Test(groups = { "e2e" }, priority = 1)
	public void mentionRaisesTheBellCountAndOpensThePost() {
		driverB.get(baseUrl + "/home");
		int unreadBefore = stableUnreadCount();

		String title = postMentioningB();

		waitFor(driverB).until(driver -> unreadCount() > unreadBefore);

		click(driverB, By.cssSelector("button.bell"));
		click(driverB, By.xpath("(//div[@role='dialog' and @aria-label='Notifications']"
				+ "//button[contains(., 'mentioned you in a post')])[1]"));

		waitFor(driverB).until(ExpectedConditions.urlContains("/community/" + communityName + "/posts/"));
		visible(driverB, By.xpath("//*[contains(text(), '" + title + "')]"));
	}

	// Lưu ý: tại thời điểm viết, UserNavbar.vue import NotificationToast nhưng không đặt vào template,
	// nên test này được dự đoán là sẽ ĐỎ cho đến khi lỗi đó được sửa.
	@Test(groups = { "e2e" }, priority = 2)
	public void mentionShowsARealtimeToast() {
		driverB.get(baseUrl + "/home");
		stableUnreadCount();

		postMentioningB();

		visible(driverB, By.xpath("//div[@role='status' and contains(@class, 'toast')]"
				+ "//button[contains(., 'mentioned you in a post')]"));
	}

	// A đăng một bài có @tên của B (giao diện tự đổi thành thẻ mention nếu tên không trùng ai), trả về tiêu đề bài.
	private String postMentioningB() {
		String title = "E2E mention " + UUID.randomUUID().toString().substring(0, 8);
		openCommunity(driverA);
		click(driverA, By.xpath("//button[normalize-space()='Create post']"));
		visible(driverA, By.id("post-title")).sendKeys(title);
		driverA.findElement(By.id("post-content")).sendKeys("Xin chào @" + nameOfB + " ");
		click(driverA, By.cssSelector("button[form='post-composer-form']"));
		visible(driverA, By.xpath("//h2[contains(@class, 'post__title') and normalize-space()='" + title + "']"));
		return title;
	}

	private int unreadCount() {
		visible(driverB, By.cssSelector("button.bell"));
		return driverB.findElements(By.cssSelector(".unread-badge")).stream().map(WebElement::getText)
				.map(String::strip).filter(text -> !text.isEmpty())
				.mapToInt(text -> Integer.parseInt(text.replace("+", ""))).findFirst().orElse(0);
	}

	// Đợi số trên chuông đứng yên 3 giây: lúc đó số ban đầu đã tải xong và kết nối SSE đã mở.
	private int stableUnreadCount() {
		int[] last = { -1 };
		long[] since = { 0 };
		new WebDriverWait(driverB, Duration.ofSeconds(30)).until(driver -> {
			int current = unreadCount();
			if (current != last[0]) {
				last[0] = current;
				since[0] = System.currentTimeMillis();
			}
			return System.currentTimeMillis() - since[0] >= 3000;
		});
		return last[0];
	}
}
