package tn.esprit.autoloc.listings.events;

/** Evenement publie par Listings sur RabbitMQ (apres commit de la transaction). */
public interface ListingsEvent {

    /** Routing key sur l'exchange commun. */
    String routingKey();
}
