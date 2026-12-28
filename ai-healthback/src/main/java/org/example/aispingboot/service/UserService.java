package org.example.aispingboot.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.annotation.Resource;
import org.example.aispingboot.DTO.command.UserLoginCommandDTO;
import org.example.aispingboot.DTO.command.UserPasswordUpdateDTO;
import org.example.aispingboot.DTO.command.UserProfileUpdateDTO;
import org.example.aispingboot.DTO.command.UserRegisterCommandDTO;
import org.example.aispingboot.DTO.response.UserLoginResponseDTO;
import org.example.aispingboot.entity.User;
import org.example.aispingboot.enumClass.UserType;
import org.example.aispingboot.exception.BusinessException;
import org.example.aispingboot.mapper.UserMapper;
import org.example.aispingboot.service.convert.UserConvert;
import org.example.aispingboot.util.JwtTokenUtil;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService {
    @Resource
    private UserMapper userMapper;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public UserLoginResponseDTO login(UserLoginCommandDTO commandDTO) {
        //构建查询条件
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(User::getUsername, commandDTO.getUsername())
                .or()
                .eq(User::getEmail, commandDTO.getUsername());
        //调用mybatis-plus API查询用户
        User user = userMapper.selectOne(queryWrapper);
        System.out.println(user);

        //判断用户是否存在
        if(user == null) {
            throw new BusinessException("用户不存在");
        }
        //判断密码是否正确
        String inputPassword = commandDTO.getPassword().trim();
        if(!passwordEncoder.matches(inputPassword, user.getPassword())) {
            throw new BusinessException("密码错误");
        }
        //检查用户是否被禁用
        if(!user.isActive()) {
            throw new BusinessException("用户已被禁用,请联系管理员");
        }

        //生成 JWT token
        String token = JwtTokenUtil.generateToken(user.getId(), user.getUsername(), user.getUserType());
        System.out.println(token);
        UserLoginResponseDTO.UserDetailResponseDTO userInfo = UserConvert.entityToDetailResponse(user);
        return UserConvert.entityToLoginResponse(token, userInfo);
    }

    public UserLoginResponseDTO.UserDetailResponseDTO register(UserRegisterCommandDTO commandDTO) {
//        System.out.println(JSONUtil.parseObj(commandDTO));
        // 验证密码是否一致
        if(!commandDTO.getPassword().equals(commandDTO.getConfirmPassword())) {
            throw new BusinessException("两次输入密码不一致");
        }

        // 验证用户名或邮箱是否已存在
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(User::getUsername, commandDTO.getUsername());
        if(userMapper.selectCount(queryWrapper) > 0) {
            throw new BusinessException("用户名已存在");
        }

        // 验证邮箱是否已存在
        LambdaQueryWrapper<User> emailQueryWrapper = new LambdaQueryWrapper<>();
        emailQueryWrapper.eq(User::getEmail, commandDTO.getEmail());
        if(userMapper.selectCount(emailQueryWrapper) > 0) {
            throw new BusinessException("邮箱已存在");
        }

        // 用户类型验证
        if(!UserType.isValidCode(commandDTO.getUserType())) {
            throw new BusinessException("用户类型无效");
        }

        // 注册用户
        String password = commandDTO.getPassword().trim();
        String encodedPassword = passwordEncoder.encode(password);
        User user = UserConvert.registerCommandToEntity(commandDTO, encodedPassword);

        // 插入数据库
        userMapper.insert(user);
        return UserConvert.entityToDetailResponse(user);
    }

    public UserLoginResponseDTO.UserDetailResponseDTO getUserById(Long userId) {
        User user = userMapper.selectById(userId);
        if(user == null) {
            throw new BusinessException("用户不存在");
        }
        return UserConvert.entityToDetailResponse(user);
    }

    // 修改个人信息（用户名不可修改）
    public UserLoginResponseDTO.UserDetailResponseDTO updateProfile(Long userId, UserProfileUpdateDTO dto) {
        User user = userMapper.selectById(userId);
        if(user == null) {
            throw new BusinessException("用户不存在");
        }

        String email = dto.getEmail() == null ? null : dto.getEmail().trim();
        if(email != null && !email.equals(user.getEmail())) {
            LambdaQueryWrapper<User> emailWrapper = new LambdaQueryWrapper<>();
            emailWrapper.eq(User::getEmail, email)
                    .ne(User::getId, userId);
            if(userMapper.selectCount(emailWrapper) > 0) {
                throw new BusinessException("邮箱已被其他账号使用");
            }
        }

        String phone = dto.getPhone() == null ? null : dto.getPhone().trim();
        if(phone != null && phone.isEmpty()) {
            phone = null;
        }
        if(phone != null) {
            if(!phone.matches("^1[3-9]\\d{9}$")) {
                throw new BusinessException("手机号格式不正确");
            }
            LambdaQueryWrapper<User> phoneWrapper = new LambdaQueryWrapper<>();
            phoneWrapper.eq(User::getPhone, phone)
                    .ne(User::getId, userId);
            if(userMapper.selectCount(phoneWrapper) > 0) {
                throw new BusinessException("手机号已被其他账号使用");
            }
        }

        Integer gender = dto.getGender();
        if(gender != null && (gender < 0 || gender > 2)) {
            throw new BusinessException("性别取值不合法");
        }

        User update = User.builder()
                .id(userId)
                .email(email)
                .nickname(dto.getNickname())
                .phone(phone)
                .gender(gender)
                .birthday(dto.getBirthday())
                .avatar(dto.getAvatar())
                .build();
        userMapper.updateById(update);
        return UserConvert.entityToDetailResponse(userMapper.selectById(userId));
    }

    // 修改密码（两次输入需一致）
    public void updatePassword(Long userId, UserPasswordUpdateDTO dto) {
        User user = userMapper.selectById(userId);
        if(user == null) {
            throw new BusinessException("用户不存在");
        }
        String newPassword = dto.getNewPassword() == null ? "" : dto.getNewPassword().trim();
        String confirmPassword = dto.getConfirmPassword() == null ? "" : dto.getConfirmPassword().trim();
        if(!newPassword.equals(confirmPassword)) {
            throw new BusinessException("两次输入的密码不一致");
        }
        if(newPassword.length() < 6 || newPassword.length() > 20) {
            throw new BusinessException("密码长度必须在6到20之间");
        }
        if(passwordEncoder.matches(newPassword, user.getPassword())) {
            throw new BusinessException("新密码不能与原密码相同");
        }

        User update = User.builder()
                .id(userId)
                .password(passwordEncoder.encode(newPassword))
                .build();
        userMapper.updateById(update);
    }
}