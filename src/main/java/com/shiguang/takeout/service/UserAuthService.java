package com.shiguang.takeout.service;

import com.shiguang.takeout.common.BusinessException;
import com.shiguang.takeout.common.JwtUtil;
import com.shiguang.takeout.common.ResultCode;
import com.shiguang.takeout.dto.UserLoginDTO;
import com.shiguang.takeout.entity.User;
import com.shiguang.takeout.mapper.UserMapper;
import com.shiguang.takeout.vo.UserLoginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 用户端登录：手机号 + 短信验证码
 *
 * 练习 1：验证码改为 6 位随机数，不再返回给前端；
 *         演示环境打印到控制台代替发短信，真实项目应写入 Redis 并设过期。
 */
@Service
@RequiredArgsConstructor
public class UserAuthService {

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;

    /** 手机号 -> 验证码（内存模拟 Redis；重启后失效，仅用于演示） */
    private final Map<String, String> codeCache = new ConcurrentHashMap<>();
    private final Random random = new Random();

    /**
     * 发送验证码
     *
     * 生成 6 位随机数，存入内存并打印到控制台（代替真实短信）。
     * 注意：验证码绝不放在响应里返回给前端。
     */
    public void sendCode(String phone) {
        if (phone == null || !phone.matches("^1[3-9]\\d{9}$")) {
            throw new BusinessException("手机号格式不正确");
        }
        // 6 位随机数，不足前面补 0
        String code = String.format("%06d", random.nextInt(1000000));
        codeCache.put(phone, code);
        // 演示环境：真实项目这里调用短信服务商接口发送，并把验证码写进 Redis（设 5 分钟过期）
        System.out.println("【演示验证码】手机号 " + phone + " 的登录验证码为：" + code);
    }

    /**
     * 登录 / 注册
     */
    public UserLoginVO login(UserLoginDTO dto) {
        // ① 校验验证码：从内存取出该手机号对应的验证码比对
        String savedCode = codeCache.get(dto.getPhone());
        if (savedCode == null || !savedCode.equals(dto.getCode())) {
            throw new BusinessException(ResultCode.LOGIN_FAILED, "验证码不正确");
        }
        // 验证码一次性：校验通过后立即删除，防止被重复使用
        codeCache.remove(dto.getPhone());

        // ② 按手机号查人
        User user = userMapper.getByPhone(dto.getPhone());
        boolean isNew = false;

        // ③ 查不到 —— 这就是新用户，就地完成注册
        if (user == null) {
            user = new User();
            user.setPhone(dto.getPhone());
            // 昵称自动生成：食光用户 + 手机后四位，例如「食光用户1111」
            user.setName("食光用户" + dto.getPhone().substring(7));
            userMapper.insert(user);
            isNew = true;
        }

        // ④ 签发用户端令牌（用 user-secret，管理端接口验不过）
        String token = jwtUtil.createUserToken(user.getId());
        return new UserLoginVO(token, user.getId(), user.getPhone(), user.getName(), isNew);
    }

    public User getById(Long id) {
        return userMapper.getById(id);
    }
}
