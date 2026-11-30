package com.esmile.shop.service.impl;

import com.esmile.shop.enums.ErrorCode;
import com.esmile.shop.exception.BizException;
import com.esmile.shop.model.UserVO;
import com.esmile.shop.repository.UserRepository;
import com.esmile.shop.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * @Description 用户服务实现
 * @Date 11/29/2026
 * @Created by nisran
 */
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;

    @Override
    public UserVO getUser(Long id) {
        return userRepository.findById(id)
                .map(u -> new UserVO(u.getId(), u.getUsername(), u.getPhone(), u.getIdCard(), u.getRoles(), u.getPoints()))
                .orElseThrow(() -> new BizException(ErrorCode.USER_NOT_FOUND, "用户不存在: id=" + id, HttpStatus.NOT_FOUND));
    }
}
