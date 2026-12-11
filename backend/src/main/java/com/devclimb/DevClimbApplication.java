package com.devclimb;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.ManagementWebSecurityAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;

// Xác thực đã do FirebaseAuthenticationFilter đảm nhiệm. ManagementWebSecurityAutoConfiguration (của actuator)
// cần bean HttpSecurity do ServletWebSecurityAutoConfiguration tạo, mà cấu hình đó đã bị loại ở đây,
// nên phải loại cả hai, nếu không ứng dụng không khởi động được.
@SpringBootApplication(exclude = {
		ServletWebSecurityAutoConfiguration.class,
		ManagementWebSecurityAutoConfiguration.class,
		UserDetailsServiceAutoConfiguration.class
})
public class DevClimbApplication {

	public static void main(String[] args) {
		SpringApplication.run(DevClimbApplication.class, args);
	}

}
