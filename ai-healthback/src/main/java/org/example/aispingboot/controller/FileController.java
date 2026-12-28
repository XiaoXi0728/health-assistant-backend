package org.example.aispingboot.controller;

import com.auth0.jwt.interfaces.DecodedJWT;
import org.example.aispingboot.common.Result;
import org.example.aispingboot.common.ResultCode;
import org.example.aispingboot.entity.SysFileInfo;
import org.example.aispingboot.service.FileService;
import org.example.aispingboot.util.JwtTokenUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/file")
public class FileController {
    @Autowired
    private FileService fileService;

    // 文件上传（form-data）
    @PostMapping("/upload")
    public Result<Map<String, Object>> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "businessType", required = false) String businessType,
            @RequestParam(value = "businessId", required = false) String businessId,
            @RequestParam(value = "businessField", required = false) String businessField) {
        String token = JwtTokenUtil.getCurrentToken();
        DecodedJWT jwt = JwtTokenUtil.verifyToken(token);
        Long userId = jwt.getClaim("userId").asLong();

        SysFileInfo fileInfo;
        try {
            fileInfo = fileService.upload(file, businessType, businessId, businessField, userId);
        } catch (IllegalArgumentException e) {
            return Result.error(ResultCode.BUSINESS_ERROR.getCode(), e.getMessage(), null);
        } catch (IOException e) {
            return Result.error(ResultCode.BUSINESS_ERROR.getCode(), "文件保存失败", null);
        }

        // filePath/path 为相对路径（前端拼接文件baseUrl后展示），url 为完整访问地址
        String url = ServletUriComponentsBuilder.fromCurrentContextPath().path(fileInfo.getFilePath()).toUriString();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", fileInfo.getId());
        data.put("fileName", fileInfo.getOriginalName());
        data.put("fileType", fileInfo.getFileType());
        data.put("fileSize", fileInfo.getFileSize());
        data.put("filePath", fileInfo.getFilePath());
        data.put("path", fileInfo.getFilePath());
        data.put("url", url);
        return Result.ok(data);
    }
}
