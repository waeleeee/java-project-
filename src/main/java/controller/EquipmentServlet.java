package controller;

import enums.EquipmentStatus;
import enums.RoleName;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;
import java.io.IOException;
import service.CatalogueService;
import service.EquipmentService;
import service.MaintenanceRequestService;
import util.PhotoFile;

/** Equipment: view for ADMIN/MANAGER/TECHNICIAN, modify for ADMIN. Photos are visible to every signed-in user. */
// The limits here only protect the server. They are above PhotoFile.MAX_BYTES so that a slightly too large photo still
// reaches PhotoFile, which explains the problem to the user.
@MultipartConfig(maxFileSize = 30L * 1024 * 1024, maxRequestSize = 31L * 1024 * 1024, fileSizeThreshold = 31 * 1024 * 1024)
@WebServlet(name = "EquipmentServlet", urlPatterns = "/equipment/*")
public class EquipmentServlet extends BaseServlet {
    private final EquipmentService equipment = new EquipmentService();
    private final CatalogueService catalogue = new CatalogueService();
    private final MaintenanceRequestService requests = new MaintenanceRequestService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if ("/photo".equals(sub(req))) {
            byte[] photo = equipment.photo(idParam(req, "id"), "small".equals(str(req, "size")));
            resp.setContentType("image/jpeg");
            resp.setContentLength(photo.length);
            resp.setHeader("Cache-Control", "private, max-age=86400"); // the address changes with the photo
            resp.getOutputStream().write(photo);
            return;
        }
        require(req, RoleName.ADMIN, RoleName.MANAGER, RoleName.TECHNICIAN);
        req.setAttribute("equipmentStatuses", EquipmentStatus.values());
        switch (sub(req)) {
            case "":
                String q = str(req, "q");
                EquipmentStatus st = enumOrNull(req, "status", EquipmentStatus.class);
                setPaginatedItems(req, equipment.search(q, st), 12);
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
                PhotoFile first = uploadedPhoto(req);
                entity.Equipment created = equipment.create(str(req, "name"), str(req, "description"), str(req, "serialNumber"),
                        enumOrNull(req, "status", EquipmentStatus.class), str(req, "location"),
                        str(req, "requiredSpecialty"), optionalId(req, "equipmentTypeId"),
                        dateParam(req, "purchaseDate"), userId(req));
                if (first != null) {
                    equipment.savePhoto(created.getId(), first, userId(req));
                }
                flash(req, "success", "Equipment added");
                redirect(req, resp, "/equipment/view?id=" + created.getId());
                break;
            case "/edit":
                Long id = idParam(req, "id");
                PhotoFile photo = uploadedPhoto(req); // checked before anything is saved
                equipment.update(id, str(req, "name"), str(req, "description"), str(req, "serialNumber"),
                        enumOrNull(req, "status", EquipmentStatus.class), str(req, "location"),
                        str(req, "requiredSpecialty"), optionalId(req, "equipmentTypeId"),
                        dateParam(req, "purchaseDate"), userId(req));
                if (photo != null) {
                    equipment.savePhoto(id, photo, userId(req));
                } else if ("true".equals(str(req, "removePhoto"))) {
                    equipment.removePhoto(id, userId(req));
                }
                flash(req, "success", "Equipment updated");
                redirect(req, resp, "/equipment/view?id=" + id);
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

    /** The photo sent with the form, or null when none was chosen. */
    private static PhotoFile uploadedPhoto(HttpServletRequest req) throws ServletException, IOException {
        String type = req.getContentType();
        Part part = type != null && type.startsWith("multipart/form-data") ? req.getPart("photo") : null;
        if (part == null || part.getSize() == 0) {
            return null;
        }
        try (var in = part.getInputStream()) {
            return PhotoFile.of(in.readNBytes(PhotoFile.MAX_BYTES + 1));
        }
    }
}
