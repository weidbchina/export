package com.example.exporter.web;

import com.example.exporter.config.ExporterProperties;
import com.example.exporter.model.ConnectionConfig;
import com.example.exporter.model.ExportTask;
import com.example.exporter.model.TaskHistoryRecord;
import com.example.exporter.repository.TaskHistoryRepository;
import com.example.exporter.service.ConnectionService;
import com.example.exporter.service.PathSafetyService;
import com.example.exporter.service.TaskQueueService;
import com.example.exporter.service.TaskService;
import com.example.exporter.web.form.ConnectionForm;
import com.example.exporter.web.form.TaskForm;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.validation.Valid;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
public class MainController {
    private final ConnectionService connectionService;
    private final TaskService taskService;
    private final TaskQueueService taskQueueService;
    private final TaskHistoryRepository taskHistoryRepository;
    private final PathSafetyService pathSafetyService;
    private final ExporterProperties exporterProperties;

    public MainController(ConnectionService connectionService,
                          TaskService taskService,
                          TaskQueueService taskQueueService,
                          TaskHistoryRepository taskHistoryRepository,
                          PathSafetyService pathSafetyService,
                          ExporterProperties exporterProperties) {
        this.connectionService = connectionService;
        this.taskService = taskService;
        this.taskQueueService = taskQueueService;
        this.taskHistoryRepository = taskHistoryRepository;
        this.pathSafetyService = pathSafetyService;
        this.exporterProperties = exporterProperties;
    }

    @GetMapping("/")
    public String index(Model model) {
        List<ConnectionConfig> connections = connectionService.findAll();
        List<ExportTask> tasks = taskService.findAll();
        List<TaskHistoryRecord> histories = taskHistoryRepository.latest();
        model.addAttribute("connections", connections);
        model.addAttribute("tasks", tasks);
        model.addAttribute("histories", histories);
        model.addAttribute("connectionForm", new ConnectionForm());
        TaskForm taskForm = new TaskForm();
        taskForm.setOutputDir(exporterProperties.getBaseDir());
        model.addAttribute("taskForm", taskForm);
        model.addAttribute("queueSize", taskQueueService.getQueueSize());
        model.addAttribute("activeCount", taskQueueService.getActiveCount());
        return "index";
    }

    @PostMapping("/connections/save")
    public String saveConnection(@Valid @ModelAttribute("connectionForm") ConnectionForm form,
                                 BindingResult bindingResult,
                                 RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("error", "连接信息不完整");
            return "redirect:/";
        }
        try {
            connectionService.save(form);
            redirectAttributes.addFlashAttribute("message", "连接已保存");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "连接保存失败: " + ex.getMessage());
        }
        return "redirect:/";
    }

    @PostMapping("/connections/test")
    public String testConnection(@Valid @ModelAttribute("connectionForm") ConnectionForm form,
                                 BindingResult bindingResult,
                                 RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("error", "连接信息不完整");
            return "redirect:/";
        }
        try {
            connectionService.testConnection(form);
            redirectAttributes.addFlashAttribute("message", "连接测试成功");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "连接测试失败: " + ex.getMessage());
        }
        return "redirect:/";
    }

    @PostMapping("/connections/delete/{id}")
    public String deleteConnection(@PathVariable("id") String id, RedirectAttributes redirectAttributes) {
        connectionService.deleteById(id);
        redirectAttributes.addFlashAttribute("message", "连接已删除");
        return "redirect:/";
    }

    @PostMapping("/tasks/save")
    public String saveTask(@Valid @ModelAttribute("taskForm") TaskForm form,
                           BindingResult bindingResult,
                           RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("error", "任务信息不完整");
            return "redirect:/";
        }
        try {
            taskService.save(form);
            redirectAttributes.addFlashAttribute("message", "任务已保存");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "任务保存失败: " + ex.getMessage());
        }
        return "redirect:/";
    }

    @PostMapping("/tasks/delete/{id}")
    public String deleteTask(@PathVariable("id") String id, RedirectAttributes redirectAttributes) {
        taskService.deleteById(id);
        redirectAttributes.addFlashAttribute("message", "任务已删除");
        return "redirect:/";
    }

    @PostMapping("/tasks/run/{id}")
    public String runTask(@PathVariable("id") String id, RedirectAttributes redirectAttributes) {
        taskQueueService.submit(id);
        redirectAttributes.addFlashAttribute("message", "任务已进入队列");
        return "redirect:/";
    }

    @PostMapping("/tasks/cancel/{id}")
    public String cancelTask(@PathVariable("id") String id, RedirectAttributes redirectAttributes) {
        taskQueueService.cancel(id);
        redirectAttributes.addFlashAttribute("message", "已发出取消请求");
        return "redirect:/";
    }

    @GetMapping("/tasks/{id}/progress")
    @ResponseBody
    public Map<String, Object> taskProgress(@PathVariable("id") String id) {
        ExportTask task = taskService.requireById(id);
        Map<String, Object> data = new HashMap<String, Object>();
        data.put("status", task.getStatus().name());
        data.put("exportedRows", task.getExportedRows());
        data.put("totalRows", task.getTotalRows());
        data.put("exportedFiles", task.getExportedFiles());
        data.put("currentFileName", task.getCurrentFileName());
        data.put("errorMessage", task.getErrorMessage());
        data.put("generatedFiles", task.getGeneratedFiles());
        return data;
    }

    @GetMapping("/downloads")
    public ResponseEntity<Resource> downloadFile(@RequestParam("file") String file) throws Exception {
        Path path = pathSafetyService.safeResolveFile(file);
        if (!Files.exists(path)) {
            return ResponseEntity.notFound().build();
        }
        Resource resource = new FileSystemResource(path.toFile());
        String fileName = path.getFileName().toString();
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8.name()).replace("+", "%20");
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .body(resource);
    }
}
