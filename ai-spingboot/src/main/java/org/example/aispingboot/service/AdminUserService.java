package org.example.aispingboot.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.annotation.Resource;
import org.example.aispingboot.DTO.command.AdminUserCreateDTO;
import org.example.aispingboot.DTO.command.AdminUserStatusUpdateDTO;
import org.example.aispingboot.DTO.query.AdminUserQueryDTO;
import org.example.aispingboot.DTO.response.UserLoginResponseDTO;
import org.example.aispingboot.entity.ConsultationMessage;
import org.example.aispingboot.entity.ConsultationSession;
import org.example.aispingboot.entity.EmotionDiary;
import org.example.aispingboot.entity.PsychTestRecord;
import org.example.aispingboot.entity.User;
import org.example.aispingboot.entity.UserFavorite;
import org.example.aispingboot.enumClass.UserStatus;
import org.example.aispingboot.enumClass.UserType;
import org.example.aispingboot.exception.BusinessException;
import org.example.aispingboot.mapper.ConsultationMessageMapper;
import org.example.aispingboot.mapper.ConsultationSessionMapper;
import org.example.aispingboot.mapper.EmotionDiaryMapper;
import org.example.aispingboot.mapper.PsychTestRecordMapper;
import org.example.aispingboot.mapper.UserFavoriteMapper;
import org.example.aispingboot.mapper.UserMapper;
import org.example.aispingboot.service.convert.UserConvert;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 后台用户管理服务：分页查询、创建、删除、封禁/解封
 */
@Service
public class AdminUserService {

    @Resource
    private UserMapper userMapper;

    @Resource
    private ConsultationSessionMapper sessionMapper;

    @Resource
    private ConsultationMessageMapper messageMapper;

    @Resource
    private EmotionDiaryMapper diaryMapper;

    @Resource
    private PsychTestRecordMapper psychTestRecordMapper;

    @Resource
    private UserFavoriteMapper favoriteMapper;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    /**
     * 分页查询用户
     */
    public Page<UserLoginResponseDTO.UserDetailResponseDTO> page(AdminUserQueryDTO query) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(query.getUsername())) {
            wrapper.like(User::getUsername, query.getUsername().trim());
        }
        if (StringUtils.hasText(query.getEmail())) {
            wrapper.like(User::getEmail, query.getEmail().trim());
        }
        if (StringUtils.hasText(query.getPhone())) {
            wrapper.like(User::getPhone, query.getPhone().trim());
        }
        if (query.getUserType() != null) {
            wrapper.eq(User::getUserType, query.getUserType());
        }
        if (query.getStatus() != null) {
            wrapper.eq(User::getStatus, query.getStatus());
        }
        wrapper.orderByDesc(User::getCreatedAt);

        Page<User> page = new Page<>(query.resolveCurrent(), query.resolveSize());
        Page<User> result = userMapper.selectPage(page, wrapper);

        Page<UserLoginResponseDTO.UserDetailResponseDTO> dtoPage = new Page<>(
                result.getCurrent(), result.getSize(), result.getTotal());
        List<UserLoginResponseDTO.UserDetailResponseDTO> records = result.getRecords().stream()
                .map(UserConvert::entityToDetailResponse)
                .toList();
        dtoPage.setRecords(records);
        return dtoPage;
    }

    /**
     * 管理员创建用户（普通用户 / 管理员）
     */
    public UserLoginResponseDTO.UserDetailResponseDTO create(AdminUserCreateDTO createDTO) {
        // 用户类型校验
        if (!UserType.isValidCode(createDTO.getUserType())) {
            throw new BusinessException("无效的用户类型");
        }
        // 用户名唯一
        Long usernameCount = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getUsername, createDTO.getUsername().trim()));
        if (usernameCount > 0) {
            throw new BusinessException("用户名已存在");
        }
        // 邮箱唯一
        Long emailCount = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getEmail, createDTO.getEmail().trim()));
        if (emailCount > 0) {
            throw new BusinessException("邮箱已存在");
        }
        // 手机号唯一（填了才校验）
        String phone = StringUtils.hasText(createDTO.getPhone()) ? createDTO.getPhone().trim() : null;
        if (phone != null) {
            Long phoneCount = userMapper.selectCount(
                    new LambdaQueryWrapper<User>().eq(User::getPhone, phone));
            if (phoneCount > 0) {
                throw new BusinessException("手机号已被注册");
            }
        }

        User user = User.builder()
                .username(createDTO.getUsername().trim())
                .email(createDTO.getEmail().trim())
                .password(passwordEncoder.encode(createDTO.getPassword()))
                .nickname(StringUtils.hasText(createDTO.getNickname()) ? createDTO.getNickname().trim() : null)
                .phone(phone)
                .gender(createDTO.getGender())
                .birthday(createDTO.getBirthday())
                .userType(createDTO.getUserType())
                .status(UserStatus.NORMAL.getCode())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        userMapper.insert(user);
        return UserConvert.entityToDetailResponse(user);
    }

    /**
     * 修改用户状态（封禁 / 解封）
     *
     * @param operatorId 当前登录管理员 id，防止封禁自己
     */
    public void updateStatus(Long userId, AdminUserStatusUpdateDTO statusDTO, Long operatorId) {
        if (!UserStatus.DISABLED.getCode().equals(statusDTO.getStatus())
                && !UserStatus.NORMAL.getCode().equals(statusDTO.getStatus())) {
            throw new BusinessException("无效的状态值");
        }
        User user = mustGetUser(userId);
        if (user.getId().equals(operatorId)) {
            throw new BusinessException("不能修改自己的状态");
        }
        // 封禁管理员时，如果他是最后一个正常管理员，禁止
        if (UserType.ADMIN.getCode().equals(user.getUserType())
                && UserStatus.DISABLED.getCode().equals(statusDTO.getStatus())) {
            long normalAdminCount = userMapper.selectCount(new LambdaQueryWrapper<User>()
                    .eq(User::getUserType, UserType.ADMIN.getCode())
                    .eq(User::getStatus, UserStatus.NORMAL.getCode()));
            if (normalAdminCount <= 1) {
                throw new BusinessException("系统至少需要保留一个正常状态的管理员");
            }
        }
        user.setStatus(statusDTO.getStatus());
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
    }

    /**
     * 删除用户（级联清理关联数据）
     *
     * @param operatorId 当前登录管理员 id，防止删除自己
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long userId, Long operatorId) {
        User user = mustGetUser(userId);
        if (user.getId().equals(operatorId)) {
            throw new BusinessException("不能删除自己");
        }
        // 删除管理员时，必须保证系统里还剩至少一个管理员
        if (UserType.ADMIN.getCode().equals(user.getUserType())) {
            long adminCount = userMapper.selectCount(
                    new LambdaQueryWrapper<User>().eq(User::getUserType, UserType.ADMIN.getCode()));
            if (adminCount <= 1) {
                throw new BusinessException("系统至少需要保留一个管理员");
            }
        }

        // 级联清理关联数据
        // 1. 先拿到该用户所有会话 id，再删会话消息
        List<Long> sessionIds = sessionMapper.selectList(
                        new LambdaQueryWrapper<ConsultationSession>().eq(ConsultationSession::getUserId, userId))
                .stream().map(ConsultationSession::getId).toList();
        if (!sessionIds.isEmpty()) {
            messageMapper.delete(new LambdaQueryWrapper<ConsultationMessage>()
                    .in(ConsultationMessage::getSessionId, sessionIds));
        }
        // 2. 会话
        sessionMapper.delete(new LambdaQueryWrapper<ConsultationSession>()
                .eq(ConsultationSession::getUserId, userId));
        // 3. 情绪日记
        diaryMapper.delete(new LambdaQueryWrapper<EmotionDiary>().eq(EmotionDiary::getUserId, userId));
        // 4. 测评记录
        psychTestRecordMapper.delete(new LambdaQueryWrapper<PsychTestRecord>()
                .eq(PsychTestRecord::getUserId, userId));
        // 5. 收藏
        favoriteMapper.delete(new LambdaQueryWrapper<UserFavorite>().eq(UserFavorite::getUserId, userId));

        // 6. 最后删用户
        userMapper.deleteById(userId);
    }

    private User mustGetUser(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        return user;
    }
}
