package com.esmile.shop.config;

import com.esmile.announcement.entity.AnnouncementEntity;
import com.esmile.announcement.repository.AnnouncementRepository;
import com.esmile.shop.enums.AppRole;
import com.esmile.shop.entity.ProductEntity;
import com.esmile.shop.entity.UserEntity;
import com.esmile.shop.repository.ProductRepository;
import com.esmile.shop.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Set;

/**
 * @Description 种子数据（幂等：exists 判断防重启撞 unique）
 * @Date 11/28/2026
 * @Created by nisran
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final AnnouncementRepository announcementRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        seedUser("admin", "ROLE_ADMIN", "13800000001", "110101199001011234", true);
        seedUser("user", "ROLE_USER", "13900000002", "110101199202022345", true);
        seedUser("disabled", "ROLE_USER", "13700000003", "110101199303033456", false); // T3 禁用账号用例
        seedProduct("iPhone 17 Pro", "8999.00", 100);
        seedProduct("机械键盘 K870", "399.00", 200);
        seedAnnouncement("系统升级维护公告", "本周六 02:00-04:00 停机维护，期间服务暂不可用，敬请谅解。", true);
        seedAnnouncement("新品上架预告", "下一代旗舰手机开售倒计时，关注店铺首页获取第一手信息。", true);
    }

    private void seedUser(String username, String role, String phone, String idCard, boolean enabled) {
        if (userRepository.existsByUsername(username)) {
            return;
        }
        UserEntity user = new UserEntity(username,
                passwordEncoder.encode("123456"),          // 明文只在内存，落库即摘要
                Set.of(AppRole.valueOf(role)), phone, idCard);
        user.setEnabled(enabled);
        userRepository.save(user);
        log.info("种子用户已写入: {}", username);
    }

    private void seedProduct(String name, String price, int stock) {
        if (productRepository.existsByName(name)) {
            return;
        }
        productRepository.save(new ProductEntity(name, new BigDecimal(price), stock));
        log.info("种子商品已写入: {}", name);
    }

    private void seedAnnouncement(String title, String content, boolean enabled) {
        if (announcementRepository.existsByTitle(title)) {
            return;
        }
        announcementRepository.save(new AnnouncementEntity(title, content, enabled));
        log.info("种子公告已写入: {}", title);
    }
}
