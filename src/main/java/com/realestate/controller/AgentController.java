package com.realestate.controller;

import com.realestate.dao.AgentDAO;
import com.realestate.model.Agent;
import com.realestate.model.Property;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/agents")
public class AgentController {

    private final AgentDAO agentDAO;

    public AgentController(AgentDAO agentDAO) {
        this.agentDAO = agentDAO;
    }

    @GetMapping
    public List<Agent> list() {
        return agentDAO.findAll();
    }

    @GetMapping("/{id}")
    public Agent getById(@PathVariable int id) {
        return agentDAO.findById(id);
    }

    @GetMapping("/{id}/properties")
    public List<Property> getProperties(@PathVariable int id) {
        return agentDAO.findAssignedProperties(id);
    }

    @PostMapping
    public ResponseEntity<Agent> create(@RequestBody Agent agent) {
        return ResponseEntity.status(HttpStatus.CREATED).body(agentDAO.create(agent));
    }

    @PutMapping("/{id}")
    public Agent update(@PathVariable int id, @RequestBody Agent agent) {
        return agentDAO.update(id, agent);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable int id) {
        agentDAO.delete(id);
        return Map.of("message", "Agent deleted successfully");
    }
}
