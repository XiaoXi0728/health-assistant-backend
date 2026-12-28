package org.example.aispingboot.service;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import org.example.aispingboot.entity.SysFileInfo;
import org.example.aispingboot.mapper.SysFileInfoMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

@Service
public class FileService {
    // 允许上传的图片扩展名
    private static final List<String> IMAGE_EXTENSIONS = Arrays.asList("jpg", "jpeg", "png", "gif", "webp", "bmp");

    @Value("${file.upload-dir:uploads}")
    private String uploadDir;

    @Autowired
    private SysFileInfoMapper sysFileInfoMapper;

    // 保存上传文件，返回可访问的相对路径，失败抛异常
    public SysFileInfo upload(MultipartFile file, String businessType, String businessId, String businessField,
                              Long uploadUserId) throws IOException {
        if(file == null || file.isEmpty()) {
            throw new IllegalArgumentException("上传文件不能为空");
        }
        String originalName = StrUtil.isBlank(file.getOriginalFilename()) ? "unknown" : file.getOriginalFilename();
        String extension = getExtension(originalName);
        if(!IMAGE_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("仅支持图片文件（jpg/jpeg/png/gif/webp/bmp）");
        }

        // 按 业务类型/年-月 分目录存储，文件名用UUID避免重名
        String type = StrUtil.isBlank(businessType) ? "COMMON" : businessType.toUpperCase(Locale.ROOT);
        String monthDir = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        String fileName = IdUtil.fastSimpleUUID() + "." + extension;
        String relativePath = "/uploads/" + type + "/" + monthDir + "/" + fileName;

        File targetDir = new File(new File(uploadDir).getAbsoluteFile(), type + File.separator + monthDir);
        if(!targetDir.exists() && !targetDir.mkdirs()) {
            throw new IOException("创建上传目录失败");
        }
        File target = new File(targetDir, fileName);
        file.transferTo(target);

        SysFileInfo fileInfo = new SysFileInfo();
        fileInfo.setOriginalName(originalName);
        fileInfo.setFilePath(relativePath);
        fileInfo.setFileSize(file.getSize());
        fileInfo.setFileType(extension.toUpperCase(Locale.ROOT));
        fileInfo.setBusinessType(type);
        fileInfo.setBusinessId(businessId);
        fileInfo.setBusinessField(businessField);
        fileInfo.setUploadUserId(uploadUserId);
        fileInfo.setIsTemp(0);
        fileInfo.setStatus(1);
        fileInfo.setCreateTime(LocalDateTime.now());
        sysFileInfoMapper.insert(fileInfo);
        return fileInfo;
    }

    // 取文件扩展名（小写），无扩展名返回空串
    private String getExtension(String fileName) {
        int index = fileName.lastIndexOf('.');
        if(index < 0 || index == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(index + 1).toLowerCase(Locale.ROOT);
    }
}
