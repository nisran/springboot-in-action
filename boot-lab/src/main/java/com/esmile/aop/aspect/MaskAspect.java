package com.esmile.aop.aspect;

import com.esmile.aop.util.MaskUtils;
import com.esmile.shop.model.UserVO;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * @Description 数据脱敏：@AfterReturning 对返回的 UserVO 就地掩码；app.aop.mask.enabled=false 可关
 * @Date 11/28/2026
 * @Created by nisran
 */
@Slf4j
@Aspect
@Component
@ConditionalOnProperty(prefix = "app.aop.mask", name = "enabled", havingValue = "true", matchIfMissing = true)
public class MaskAspect {

    @AfterReturning(pointcut = "execution(* com.esmile.shop.service..*(..))", returning = "result")
    public void mask(Object result) {
        if (result instanceof UserVO vo) {
            MaskUtils.mask(vo);
            log.info("[AOP脱敏] 返回值已按 @Mask 规则掩码: {}", vo);
        }
    }
}
