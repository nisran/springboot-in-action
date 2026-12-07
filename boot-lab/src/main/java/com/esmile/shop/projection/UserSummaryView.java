package com.esmile.shop.projection;

/**
 * @Description 用户摘要接口投影（closed）：getter 名对齐实体属性，Spring Data 自动生成只含三列的 select
 * @Date 12/6/2026
 * @Created by nisran
 */
public interface UserSummaryView {

    Long getId();

    String getUsername();

    int getPoints();
}
