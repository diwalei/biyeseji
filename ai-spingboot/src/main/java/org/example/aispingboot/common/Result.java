package org.example.aispingboot.common;

import lombok.Data;

//Data注解绑定set，get
@Data
public class Result<T> {
    private String code;
    private String msg;
//    接受泛型，根据传入的决定
    private T data;
//返回成功的方法。
    public static <T> Result<T> ok() {
        Result<T> result = new Result<>();
        result.setCode(ResultCode.SUCCESS.getCode());
        result.setMsg(ResultCode.SUCCESS.getMsg());
        return result;
    }

    // 方法重载
    public static <T> Result<T> ok(T data) {
//        调用ok方法，就不用再写
        Result<T> result = ok();
        result.setData(data);
        return result;
    }
// 使用枚举来设置，避免重复
    public static <T> Result<T> error() {
        Result<T> result = new Result<>();
        result.setCode(ResultCode.ERROR.getCode());
        result.setMsg(ResultCode.ERROR.getMsg());
        return result;
    }

    public static <T> Result<T> error(String code, String msg, T data) {
        Result<T> result = new Result<>();
        result.setCode(code);
        result.setMsg(msg);
        result.setData(data);
        return result;
    }
}
