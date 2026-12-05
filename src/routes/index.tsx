import { createFileRoute } from "@tanstack/react-router";
import { Orchard } from "@/components/orchard";

export const Route = createFileRoute("/")({ component: Orchard });
