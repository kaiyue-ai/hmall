package com.hmall.gateway.config.routers;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.alibaba.cloud.nacos.NacosConfigManager;
import com.alibaba.nacos.api.config.listener.Listener;
import com.alibaba.nacos.api.exception.NacosException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.cloud.gateway.route.RouteDefinitionWriter;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import javax.annotation.PostConstruct;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;

@Component
@Slf4j
@RequiredArgsConstructor
public class DynamicRouteLoader {
    private final NacosConfigManager nacosConfigManager;
    private final RouteDefinitionWriter routeDefinitionWriter;
    private final String dataId="gateway-routes.json";
    private final String group="DEFAULT_GROUP";
    private final Set<String> routeIds=new HashSet<>();
    @PostConstruct
    public void initRouteConfigListener() throws NacosException {
        // 项目启动先拉取配置,并且添加配置监听器
        String configInfo = nacosConfigManager.getConfigService().getConfigAndSignListener(dataId, group, 5000, new Listener() {
            @Override
            public Executor getExecutor() {
                return null;
            }
            @Override
            public void receiveConfigInfo(String s) {
                // 监听到配置变更,需要更新路由表
                updateConfigInfo(s);
            }
        });
        // 第一次读取到配置,也需要更新到路由表
        updateConfigInfo(configInfo);
    }

    /**
     * 更新配置信息
     *
     * @param configInfo 配置信息
     *///
    public void updateConfigInfo(String configInfo){
        log.debug("监听到路由配置信息:{}",configInfo);
        // 解析json对象,转为RouteDefinition
        List<RouteDefinition> list = JSONUtil.toList(configInfo, RouteDefinition.class);
        // 删除旧的路由表
        routeIds.forEach(routeId -> {
            // 如果不调用subscribe()方法,则啥都不会发生
            routeDefinitionWriter.delete(Mono.just(routeId)).subscribe();
        });
        routeIds.clear();
        // 更新路由表
        for (RouteDefinition routeDefinition : list) {
            // 更新路由表并订阅
            routeDefinitionWriter.save(Mono.just(routeDefinition)).subscribe();
            // 记录路由id,便于下一次路由的删除
            routeIds.add(routeDefinition.getId());
        }
    }

}
