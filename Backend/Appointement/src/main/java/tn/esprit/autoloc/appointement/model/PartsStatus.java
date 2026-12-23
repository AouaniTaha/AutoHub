package tn.esprit.autoloc.appointement.model;

/**
 * État des pièces liées à un rendez-vous (mis à jour via les événements ORDER).
 */
public enum PartsStatus {
    NONE,
    WAITING_PARTS,
    READY,
    ORDER_CANCELLED
}
