package org.example.aispingboot.DTO.command;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * 修改个人信息请求（用户名不可修改）
 */
@Data
public class UserProfileUpdateDTO {
    // 昵称
    @Size(max = 50, message = "昵称长度不能超过50个字符")
    private String nickname;

    // 邮箱
    @NotBlank(message = "邮箱不能为空")
    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱长度不能超过100个字符")
    private String email;

    // 手机号（可为空）
    private String phone;

    // 性别 0:保密 1:男 2:女
    private Integer gender;

    // 生日
    private LocalDate birthday;

    // 头像
    @Size(max = 255, message = "头像路径长度不能超过255个字符")
    private String avatar;
}
