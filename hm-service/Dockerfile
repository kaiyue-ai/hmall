FROM mirrors.tencent.com/library/openjdk:17-jdk-slim
# 设定时区
ENV TZ=Asia/Shanghai
RUN ln -snf /usr/share/zoneinfo/$TZ /etc/localtime && echo $TZ > /etc/timezone

# 拷贝jar包 (确保你的 target 目录下生成的 jar 包名确实是这个)
COPY hm-service.jar /app.jar

# 入口：针对 JDK 17 优化了启动参数
ENTRYPOINT ["java", "-jar", "/app.jar"]