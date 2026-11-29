package com.esmile.shop.service;

import com.esmile.shop.model.UserVO;

/**
 * @Description 用户服务接口（实现见 service.impl；接口先行，方便测试替身与后续切面/事务章替换实现）
 * @Date 11/29/2026
 * @Created by nisran
 */
public interface UserService {

    UserVO getUser(Long id);
}
