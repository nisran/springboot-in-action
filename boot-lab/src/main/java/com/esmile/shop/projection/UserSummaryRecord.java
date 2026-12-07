package com.esmile.shop.projection;

/**
 * @Description 用户摘要 record 投影：构造器参数与实体属性同名，供 @Query select new 实例化
 * @Date 12/6/2026
 * @Created by nisran
 */
public record UserSummaryRecord(Long id, String username, int points) {
}
