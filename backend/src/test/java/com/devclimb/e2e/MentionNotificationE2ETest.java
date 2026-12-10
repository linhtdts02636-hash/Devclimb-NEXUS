package com.devclimb.e2e;

import java.time.Duration;
import java.util.UUID;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.annotations.Test;

import com.devclimb.e2e.support.E2ETwoUserSupport;

// KH-E2E-02. A đăng bài @B -> trình duyệt của B (không tải lại trang) tăng số trên chuông, bấm vào mở đúng bài, và hiện toast.
// Chuông và toast tách thành hai test để lỗi của cái này không che mất cái kia.
public class MentionNotificationE2ETest extends E2ETwoUserSupport {

	@Test(groups = { "e2e" }, priority = 1)
	public void mentionRaisesTheBellCountAndOpensThePost() {
		asB();
		open("/home");
		int unreadBefore = stableUnreadCount();

		String title = postMentioningB();

		asB();
		wait.until(browser -> unreadCount() > unreadBefore);

		asB();
		click(By.cssSelector("button.bell"));
		click(By.xpath("(//div[@role='dialog' and @aria-label='Notifications']"
				+ "//button[contains(., 'mentioned you in a post')])[1]"));

		wait.until(ExpectedConditions.urlContains("/community/" + communityName + "/posts/"));
		waitForVisible(By.xpath("//*[contains(text(), '" + title + "')]"));
	}

	// Lưu ý: tại thời điểm viết, UserNavbar.vue import NotificationToast nhưng không đặt vào template,
	// nên test này được dự đoán là sẽ ĐỎ cho đến khi lỗi đó được sửa.
	@Test(groups = { "e2e" }, priority = 2)
	public void mentionShowsARealtimeToast() {
		asB();
		open("/home");
		stableUnreadCount();

		postMentioningB();

		asB();
		waitForVisible(By.xpath("//div[@role='status' and contains(@class, 'toast')]"
				+ "//button[contains(., 'mentioned you in a post')]"));
	}

	// A đăng một bài có @tên của B (giao diện tự đổi thành thẻ mention nếu tên không trùng ai), trả về tiêu đề bài.
	private String postMentioningB() {
		String title = "E2E mention " + UUID.randomUUID().toString().substring(0, 8);
		asA();
		openCommunity();
		click(By.xpath("//button[normalize-space()='Create post']"));
		type(By.id("post-title"), title);
		waitForVisible(By.id("post-content")).sendKeys("Xin chào @" + nameOfB + " ");
		click(By.cssSelector("button[form='post-composer-form']"));
		waitForVisible(By.xpath("//h2[contains(@class, 'post__title') and normalize-space()='" + title + "']"));
		return title;
	}

	private int unreadCount() {
		new WebDriverWait(driverB, Duration.ofSeconds(30))
				.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector("button.bell")));
		return driverB.findElements(By.cssSelector(".unread-badge")).stream().map(WebElement::getText)
				.map(String::strip).filter(text -> !text.isEmpty())
				.mapToInt(text -> Integer.parseInt(text.replace("+", ""))).findFirst().orElse(0);
	}

	// Đợi số trên chuông đứng yên 3 giây: lúc đó số ban đầu đã tải xong và kết nối SSE đã mở.
	private int stableUnreadCount() {
		int[] last = { -1 };
		long[] since = { 0 };
		new WebDriverWait(driverB, Duration.ofSeconds(30)).until(browser -> {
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
