package controller;

import enums.EquipmentStatus;
import enums.RoleName;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import service.CatalogueService;
import service.EquipmentService;
import service.MaintenanceRequestService;

/** Equipment: view for ADMIN/MANAGER/TECHNICIAN, modify for ADMIN. */
@WebServlet(name = "EquipmentServlet", urlPatterns = "/equipment/*")
public class EquipmentServlet extends BaseServlet {
    private final EquipmentService equipment = new EquipmentService();
    private final CatalogueService catalogue = new CatalogueService();
    private final MaintenanceRequestService requests = new MaintenanceRequestService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        require(req, RoleName.ADMIN, RoleName.MANAGER, RoleName.TECHNICIAN);
        req.setAttribute("equipmentStatuses", EquipmentStatus.values());
        switch (sub(req)) {
            case "":
                String q = str(req, "q");
                EquipmentStatus st = enumOrNull(req, "status", EquipmentStatus.class);
                setPaginatedItems(req, equipment.search(q, st));
                req.setAttribute("q", q);
                req.setAttribute("statusFilter", st);
                render(req, resp, "equipment/list", "Equipment", "equipment");
                break;
            case "/view":
                Long id = idParam(req, "id");
                req.setAttribute("e", equipment.get(id));
                req.setAttribute("history", equipment.historyOf(id));
                req.setAttribute("relatedRequests", requests.list(userId(req), role(req), null, null, null).stream()
                        .filter(r -> r.getEquipment().getId().equals(id)).collect(java.util.stream.Collectors.toList()));
                render(req, resp, "equipment/view", "Equipment details", "equipment");
                break;
            case "/create":
                require(req, RoleName.ADMIN);
                req.setAttribute("equipmentTypes", catalogue.types());
                render(req, resp, "equipment/form", "New equipment", "equipment");
                break;
            case "/edit":
                require(req, RoleName.ADMIN);
                req.setAttribute("e", equipment.get(idParam(req, "id")));
                req.setAttribute("equipmentTypes", catalogue.types());
                render(req, resp, "equipment/form", "Edit equipment", "equipment");
                break;
            default:
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        require(req, RoleName.ADMIN);
        switch (sub(req)) {
            case "/create":
                equipment.create(str(req, "name"), str(req, "description"), str(req, "serialNumber"),
                        enumOrNull(req, "status", EquipmentStatus.class), str(req, "location"),
                        str(req, "requiredSpecialty"), optionalId(req, "equipmentTypeId"),
                        dateParam(req, "purchaseDate"), userId(req));
                flash(req, "success", "Equipment added");
                redirect(req, resp, "/equipment");
                break;
            case "/edit":
                equipment.update(idParam(req, "id"), str(req, "name"), str(req, "description"), str(req, "serialNumber"),
                        enumOrNull(req, "status", EquipmentStatus.class), str(req, "location"),
                        str(req, "requiredSpecialty"), optionalId(req, "equipmentTypeId"),
                        dateParam(req, "purchaseDate"), userId(req));
                flash(req, "success", "Equipment updated");
                redirect(req, resp, "/equipment");
                break;
            case "/delete":
                equipment.delete(idParam(req, "id"));
                flash(req, "success", "Equipment deleted");
                redirect(req, resp, "/equipment");
                break;
            default:
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }
}
