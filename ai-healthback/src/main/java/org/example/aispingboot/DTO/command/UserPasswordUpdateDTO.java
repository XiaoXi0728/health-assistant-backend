package org.example.aispingboot.DTO.command;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改密码请求（新密码输入两次）
 */
@Data
public class UserPasswordUpdateDTO {
    // 新密码
    @NotBlank(message = "新密码不能为空")
    @Size(min = 6, max = 20, message = "密码长度必须在6到20之间")
    private String newPassword;

    // 确认密码
    @NotBlank(message = "请再次输入新密码")
    @Size(min = 6, max = 20, message = "密码长度必须在6到20之间")
    private String confirmPassword;
}
