package com.esmile.shop.model;

import com.esmile.shop.enums.AppRole;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

/**
 * @Description 用户对外视图
 * @Date 11/29/2026
 * @Created by nisran
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserVO {

    private Long id;

    private String username;

    private String phone;

    private String idCard;

    private Set<AppRole> roles;
}
