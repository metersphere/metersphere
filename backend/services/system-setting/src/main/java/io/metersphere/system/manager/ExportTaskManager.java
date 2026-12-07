package io.metersphere.system.manager;

import io.metersphere.functional.domain.ExportTask;
import io.metersphere.functional.domain.ExportTaskExample;
import io.metersphere.functional.mapper.ExportTaskMapper;
import io.metersphere.sdk.constants.KafkaTopicConstants;
import io.metersphere.sdk.constants.MsgType;
import io.metersphere.sdk.exception.MSException;
import io.metersphere.sdk.util.JSON;
import io.metersphere.sdk.util.LogUtils;
import io.metersphere.sdk.util.Translator;
import io.metersphere.system.constants.ExportConstants;
import io.metersphere.system.uid.IDGenerator;
import jakarta.annotation.Resource;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Function;

@Service
public class ExportTaskManager {

    @Resource
    private KafkaTemplate<String, String> kafkaTemplate;
    @Resource
    private ExportTaskMapper exportTaskMapper;

    public static Map<String, Future<?>> map = new ConcurrentHashMap<>();
    /**
     * 记录每个导出任务对应的执行器，用于在任务完成或取消后关闭执行器、释放工作线程
     */
    private static final Map<String, ExecutorService> executorMap = new ConcurrentHashMap<>();
    public static final String EXPORT_CONSUME = "export_consume";


    public <T> ExportTask exportAsyncTask(String projectId, String fileId, String userId, String type, T t, Function<Object, Object> selectListFunc) throws InterruptedException {
        ExportTask exportTask = buildExportTask(projectId, fileId, userId, type);
        String taskId = exportTask.getId();
        ExecutorService executorService = Executors.newFixedThreadPool(1);
        Future<?> future = executorService.submit(() -> {
            try {
                if  (!Thread.currentThread().isInterrupted()) {
                    // 线程任务逻辑
                    LogUtils.info("Thread has been start.");
                    selectListFunc.apply(t);
                } else {
                    LogUtils.info("Thread has been interrupted.");
                }
            } finally {
                // 任务结束(成功/异常/中断)后关闭执行器，避免工作线程常驻导致线程泄漏
                executorService.shutdown();
            }
        });
        map.put(taskId, future);
        executorMap.put(taskId, executorService);
        return exportTask;
    }

    public ExportTask buildExportTask(String projectId, String fileId, String userId, String type) {
        ExportTask exportTask = new ExportTask();
        exportTask.setId(IDGenerator.nextStr());
        exportTask.setType(type);
        exportTask.setCreateUser(userId);
        exportTask.setCreateTime(System.currentTimeMillis());
        exportTask.setState(ExportConstants.ExportState.PREPARED.toString());
        exportTask.setUpdateUser(userId);
        exportTask.setUpdateTime(System.currentTimeMillis());
        exportTask.setProjectId(projectId);
        exportTask.setFileId(fileId);
        exportTaskMapper.insertSelective(exportTask);
        return exportTask;
    }

    public void sendStopMessage(String id, String userId) {
        ExportTask exportTask = new ExportTask();
        exportTask.setId(id);
        exportTask.setState(ExportConstants.ExportState.STOP.toString());
        exportTask.setUpdateUser(userId);
        exportTask.setUpdateTime(System.currentTimeMillis());
        kafkaTemplate.send(KafkaTopicConstants.EXPORT, JSON.toJSONString(exportTask));
    }

    @KafkaListener(id = EXPORT_CONSUME, topics = KafkaTopicConstants.EXPORT, groupId = EXPORT_CONSUME + "_" + "${random.uuid}")
    public void stop(ConsumerRecord<?, String> record) {
        LogUtils.info("Service consume platform_plugin message: " + record.value());
        ExportTask exportTask = JSON.parseObject(record.value(), ExportTask.class);
        if (exportTask != null && StringUtils.isNotBlank(exportTask.getId())) {
            String id = exportTask.getId();
            Future<?> future = map.remove(id);
            if (future != null) {
                // 请求中断任务线程；任务尚未开始执行时 cancel 不会进入任务体，需由下方关闭执行器兜底
                future.cancel(true);
            }
            // 关闭执行器，释放工作线程，避免取消后线程常驻
            shutdownExecutor(id);
            exportTaskMapper.updateByPrimaryKeySelective(exportTask);
        }
    }

    @Scheduled(fixedDelay = 10000)
    public void checkStop() {
        for (String next : map.keySet()) {
            if (map.get(next) != null && map.get(next).isDone()) {
                map.remove(next);
                // 任务已完成，关闭其执行器并释放工作线程
                shutdownExecutor(next);
            }
        }
    }

    /**
     * 关闭并移除指定导出任务对应的执行器，释放其工作线程
     *
     * @param id 导出任务ID
     */
    private static void shutdownExecutor(String id) {
        ExecutorService executorService = executorMap.remove(id);
        if (executorService != null) {
            executorService.shutdown();
        }
    }

    public void exportCheck(String projectId, String exportType, String userId) {
        ExportTaskExample exportTaskExample = new ExportTaskExample();
        exportTaskExample.createCriteria().andTypeEqualTo(exportType).andStateEqualTo(ExportConstants.ExportState.PREPARED.toString())
                .andCreateUserEqualTo(userId).andProjectIdEqualTo(projectId);
        exportTaskExample.setOrderByClause("create_time desc");
        if (exportTaskMapper.countByExample(exportTaskExample) > 0) {
            throw new MSException(Translator.get("export_case_task_existed"));
        }
    }

    public String getExportTaskId(String projectId, String exportType, String exportState, String userId, String fileId, String fileType) {
        List<ExportTask> exportTasks = this.getExportTasks(projectId, exportType, exportState, userId, fileId);
        String taskId;
        if (CollectionUtils.isNotEmpty(exportTasks)) {
            taskId = exportTasks.getFirst().getId();
            this.updateExportTask(ExportConstants.ExportState.SUCCESS.name(), taskId, fileType);
        } else {
            taskId = MsgType.CONNECT.name();
        }
        return taskId;
    }
    public List<ExportTask> getExportTasks(String projectId, String exportType, String exportState, String userId, String fileId) {
        ExportTaskExample exportTaskExample = new ExportTaskExample();
        ExportTaskExample.Criteria criteria = exportTaskExample.createCriteria().andCreateUserEqualTo(userId).andProjectIdEqualTo(projectId);
        if (StringUtils.isNotBlank(exportType)) {
            criteria.andTypeEqualTo(exportType);
        }
        if (StringUtils.isNotBlank(exportState)) {
            criteria.andStateEqualTo(exportState);
        }
        if (StringUtils.isNotBlank(fileId)) {
            criteria.andFileIdEqualTo(fileId);
        }
        exportTaskExample.setOrderByClause("create_time desc");
        return exportTaskMapper.selectByExample(exportTaskExample);
    }

    public void updateExportTask(String state, String taskId, String fileType) {
        ExportTask exportTask = new ExportTask();
        exportTask.setState(state);
        exportTask.setFileType(fileType);
        exportTask.setId(taskId);
        exportTaskMapper.updateByPrimaryKeySelective(exportTask);
    }
}
