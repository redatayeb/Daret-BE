package org.exemple.daretbe.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class NotificationMessageTemplates {

    private static final DateTimeFormatter FR_DATE =
            DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE);

    public TemplateContent paymentDeclared(String payerName, String groupName, int roundNumber, BigDecimal amount) {
        return new TemplateContent(
                "Paiement déclaré",
                String.format("%s a déclaré un paiement de %s MAD pour « %s » (Tour #%d).",
                        payerName, amount.toPlainString(), groupName, roundNumber));
    }

    public TemplateContent paymentConfirmed(String groupName, int roundNumber, BigDecimal amount) {
        return new TemplateContent(
                "Paiement confirmé",
                String.format("Votre cotisation de %s MAD pour « %s » (Tour #%d) a été confirmée.",
                        amount.toPlainString(), groupName, roundNumber));
    }

    public TemplateContent paymentRejected(String groupName, int roundNumber, String reason) {
        return new TemplateContent(
                "Paiement rejeté",
                String.format("Votre paiement pour « %s » (Tour #%d) a été rejeté : %s",
                        groupName, roundNumber, reason));
    }

    public TemplateContent roundClosed(String groupName, int roundNumber) {
        return new TemplateContent(
                "Tour clôturé",
                String.format("Le Tour #%d de « %s » est clôturé.", roundNumber, groupName));
    }

    public TemplateContent payoutReceived(String groupName, int roundNumber, BigDecimal payoutAmount) {
        return new TemplateContent(
                "Cagnotte reçue",
                String.format("Félicitations ! Vous recevez la cagnotte de %s MAD pour « %s » (Tour #%d).",
                        payoutAmount.toPlainString(), groupName, roundNumber));
    }

    public TemplateContent groupStarted(String groupName) {
        return new TemplateContent(
                "Groupe démarré",
                String.format("Le groupe « %s » a démarré et le calendrier des tours est disponible.", groupName));
    }

    public TemplateContent memberJoined(String memberName, String groupName) {
        return new TemplateContent(
                "Nouveau membre",
                String.format("%s a rejoint votre groupe « %s ».", memberName, groupName));
    }

    public TemplateContent paymentReminder(String groupName, int roundNumber, LocalDate dueDate, BigDecimal amount) {
        return new TemplateContent(
                "Rappel de cotisation",
                String.format("Rappel : votre cotisation de %s MAD pour « %s » (Tour #%d) est due le %s.",
                        amount.toPlainString(), groupName, roundNumber, dueDate.format(FR_DATE)));
    }

    public TemplateContent paymentOverdue(String groupName, int roundNumber, LocalDate dueDate, BigDecimal amount) {
        return new TemplateContent(
                "Cotisation en retard",
                String.format("Votre cotisation de %s MAD pour « %s » (Tour #%d, échéance %s) est en retard.",
                        amount.toPlainString(), groupName, roundNumber, dueDate.format(FR_DATE)));
    }

    public record TemplateContent(String title, String message) {}
}
